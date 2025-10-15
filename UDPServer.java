import java.net.*;
import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class UDPServer {
    private DatagramSocket socket;
    private int port;
    private int timeout;
    private int maxRetries;
    private boolean running;
    private DateTimeFormatter formatter;
    
    // Estatísticas do servidor
    private int messagesReceived = 0;
    private int messagesSent = 0;
    private LocalDateTime startTime;
    
    // Limite de tamanho da mensagem
    private static final int MAX_MESSAGE_SIZE = 512;
    
    public UDPServer(int port, int timeout, int maxRetries) {
        this.port = port;
        this.timeout = timeout;
        this.maxRetries = maxRetries;
        this.running = true;
        this.formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        this.startTime = LocalDateTime.now();
    }
    
    public void start() {
        try {
            socket = new DatagramSocket(port);
            socket.setSoTimeout(timeout);
            System.out.println("=== Servidor UDP Iniciado ===");
            System.out.println("Porta: " + port);
            System.out.println("Horário de início: " + startTime.format(formatter));
            System.out.println("\nComandos disponíveis:");
            System.out.println("  PING - Responde PONG");
            System.out.println("  UPPER <texto> - Converte para maiúsculas");
            System.out.println("  TIME - Retorna horário atual");
            System.out.println("  /info - Exibe estatísticas do servidor");
            System.out.println("  quit - Encerra o servidor\n");
            
            run();
            
        } catch (Exception e) {
            System.err.println("Erro ao iniciar servidor: " + e.getMessage());
        } finally {
            close();
        }
    }
    
    private void run() {
        byte[] buffer = new byte[MAX_MESSAGE_SIZE];
        
        while (running) {
            try {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                socket.receive(packet);
                messagesReceived++;
                
                String message = new String(packet.getData(), 0, packet.getLength()).trim();
                InetAddress clientAddress = packet.getAddress();
                int clientPort = packet.getPort();
                
                // Log da mensagem recebida
                logMessage(clientAddress, clientPort, packet.getLength(), "RECEBIDO");
                
                // Mostra mensagem na tela
                System.out.println("\n[Cliente " + clientAddress.getHostAddress() + 
                                 ":" + clientPort + "]: " + message);
                
                // Processa comando
                String response = processCommand(message);
                
                // Verifica comando de saída
                if (message.equalsIgnoreCase("quit")) {
                    System.out.println("\nComando 'quit' recebido. Encerrando servidor...");
                    running = false;
                    break;
                }
                
                // Envia resposta com retry
                if (response != null) {
                    sendWithRetry(clientAddress, clientPort, response);
                }
                
            } catch (SocketTimeoutException e) {
                // Timeout é esperado, continua o loop
                continue;
            } catch (Exception e) {
                System.err.println("Erro no servidor: " + e.getMessage());
            }
        }
        
        // Exibe estatísticas finais
        displayFinalStats();
    }
    
    private String processCommand(String message) {
        String[] parts = message.split("\\s+", 2);
        String command = parts[0].toUpperCase();
        
        switch (command) {
            case "PING":
                return "PONG";
                
            case "UPPER":
                if (parts.length < 2) {
                    return "ERRO: Use UPPER <texto>";
                }
                return parts[1].toUpperCase();
                
            case "TIME":
                LocalDateTime now = LocalDateTime.now();
                return now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"));
                
            case "/INFO":
                return getServerInfo();
                
            case "QUIT":
                return "ACK";
                
            default:
                return "ACK"; // Resposta padrão para mensagens não reconhecidas
        }
    }
    
    private String getServerInfo() {
        LocalDateTime now = LocalDateTime.now();
        long uptimeSeconds = java.time.Duration.between(startTime, now).getSeconds();
        
        return String.format("OK port=%d rx=%d tx=%d time=%s",
            port, messagesReceived, messagesSent, 
            startTime.format(DateTimeFormatter.ofPattern("HH:mm:ss")));
    }
    
    private void displayFinalStats() {
        System.out.println("\n=== Estatísticas Finais do Servidor ===");
        System.out.println("Mensagens recebidas (rx): " + messagesReceived);
        System.out.println("Mensagens enviadas (tx): " + messagesSent);
        System.out.println("Horário de início: " + startTime.format(formatter));
        System.out.println("Horário de encerramento: " + LocalDateTime.now().format(formatter));
    }
    
    private boolean sendWithRetry(InetAddress address, int port, String message) {
        // Verifica limite de tamanho
        if (message.length() > MAX_MESSAGE_SIZE) {
            System.err.println("ERRO: Mensagem excede o limite de " + MAX_MESSAGE_SIZE + " bytes");
            message = message.substring(0, MAX_MESSAGE_SIZE);
        }
        
        for (int attempt = 0; attempt < maxRetries; attempt++) {
            try {
                byte[] data = message.getBytes();
                DatagramPacket packet = new DatagramPacket(data, data.length, address, port);
                socket.send(packet);
                messagesSent++;
                
                logMessage(address, port, data.length, "ENVIADO");
                System.out.println("[Servidor]: Resposta enviada para " + 
                                 address.getHostAddress() + ":" + port);
                return true;
                
            } catch (SocketTimeoutException e) {
                System.out.println("Tentativa " + (attempt + 1) + "/" + maxRetries + 
                                 " - Timeout ao enviar para " + address.getHostAddress());
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
            } catch (Exception e) {
                System.err.println("Erro ao enviar mensagem: " + e.getMessage());
                return false;
            }
        }
        
        System.out.println("Falha ao enviar após " + maxRetries + " tentativas");
        return false;
    }
    
    private void logMessage(InetAddress address, int port, int size, String action) {
        String timestamp = LocalDateTime.now().format(formatter);
        String logEntry = String.format("[%s] %s - IP: %s, Porta: %d, Tamanho: %d bytes",
                                       timestamp, action, address.getHostAddress(), port, size);
        System.out.println(logEntry);
        
        // Salva em arquivo de log
        try (FileWriter fw = new FileWriter("udp_server.log", true);
             BufferedWriter bw = new BufferedWriter(fw);
             PrintWriter out = new PrintWriter(bw)) {
            out.println(logEntry);
        } catch (IOException e) {
            System.err.println("Erro ao escrever log: " + e.getMessage());
        }
    }
    
    private void close() {
        if (socket != null && !socket.isClosed()) {
            socket.close();
            System.out.println("Socket fechado corretamente");
        }
    }
    
    public static void main(String[] args) {
        UDPServer server = new UDPServer(9876, 5000, 3);
        server.start();
    }
}