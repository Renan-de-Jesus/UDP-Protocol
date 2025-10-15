import java.net.*;
import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Scanner;

public class UDPClient {
    private DatagramSocket socket;
    private InetAddress serverAddress;
    private int serverPort;
    private int timeout;
    private int maxRetries;
    private DateTimeFormatter formatter;
    
    // Limite de tamanho da mensagem
    private static final int MAX_MESSAGE_SIZE = 512;
    
    public UDPClient(String serverHost, int serverPort, int timeout, int maxRetries) throws UnknownHostException {
        this.serverAddress = InetAddress.getByName(serverHost);
        this.serverPort = serverPort;
        this.timeout = timeout;
        this.maxRetries = maxRetries;
        this.formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    }
    
    public void start() {
        try {
            socket = new DatagramSocket();
            socket.setSoTimeout(timeout);
            System.out.println("=== Cliente UDP Iniciado ===");
            System.out.println("Conectado a: " + serverAddress.getHostAddress() + ":" + serverPort);
            System.out.println("\nComandos disponíveis:");
            System.out.println("  PING - Testa conexão");
            System.out.println("  UPPER <texto> - Converte texto para maiúsculas");
            System.out.println("  TIME - Obtém horário do servidor");
            System.out.println("  /info - Obtém estatísticas do servidor");
            System.out.println("  /host <ip> <porta> - Muda servidor destino");
            System.out.println("  quit - Encerra cliente\n");
            
            run();
            
        } catch (Exception e) {
            System.err.println("Erro ao iniciar cliente: " + e.getMessage());
        } finally {
            close();
        }
    }
    
    private void run() {
        Scanner scanner = new Scanner(System.in, "UTF-8");
        
        while (true) {
            try {
                System.out.print("> ");
                String message = scanner.nextLine();
                
                if (message.isEmpty()) {
                    continue;
                }
                
                // Verifica limite de tamanho
                if (message.length() > MAX_MESSAGE_SIZE) {
                    System.err.println("ERRO: Mensagem excede o limite de " + MAX_MESSAGE_SIZE + " caracteres");
                    System.err.println("Mensagem será truncada.");
                    message = message.substring(0, MAX_MESSAGE_SIZE);
                }
                
                // Processa comandos locais do cliente
                if (message.startsWith("/host")) {
                    handleHostCommand(message);
                    continue;
                }
                
                // Envia mensagem com retry
                if (sendWithRetry(message)) {
                    // Verifica comando de saída
                    if (message.trim().equalsIgnoreCase("quit")) {
                        System.out.println("Encerrando cliente...");
                        break;
                    }
                    
                    // Aguarda resposta do servidor
                    waitForResponse();
                } else {
                    System.out.println("Falha ao enviar mensagem");
                }
                
            } catch (Exception e) {
                System.err.println("Erro no cliente: " + e.getMessage());
            }
        }
        
        scanner.close();
    }
    
    private void handleHostCommand(String message) {
        String[] parts = message.split("\\s+");
        if (parts.length != 3) {
            System.err.println("ERRO: Use /host <ip> <porta>");
            return;
        }
        
        try {
            String newHost = parts[1];
            int newPort = Integer.parseInt(parts[2]);
            
            serverAddress = InetAddress.getByName(newHost);
            serverPort = newPort;
            
            System.out.println("✓ Servidor alterado para: " + serverAddress.getHostAddress() + 
                             ":" + serverPort);
        } catch (NumberFormatException e) {
            System.err.println("ERRO: Porta inválida");
        } catch (UnknownHostException e) {
            System.err.println("ERRO: Host desconhecido");
        }
    }
    
    private boolean sendWithRetry(String message) {
        for (int attempt = 0; attempt < maxRetries; attempt++) {
            try {
                byte[] data = message.getBytes();
                DatagramPacket packet = new DatagramPacket(data, data.length, 
                                                          serverAddress, serverPort);
                socket.send(packet);
                
                logMessage(data.length, "ENVIADO", message);
                return true;
                
            } catch (SocketTimeoutException e) {
                System.out.println("Tentativa " + (attempt + 1) + "/" + maxRetries + " - Timeout");
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
            } catch (Exception e) {
                System.err.println("Erro ao enviar: " + e.getMessage());
                return false;
            }
        }
        
        return false;
    }
    
    private void waitForResponse() {
        try {
            byte[] buffer = new byte[MAX_MESSAGE_SIZE];
            DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
            socket.receive(packet);
            
            String response = new String(packet.getData(), 0, packet.getLength());
            logMessage(packet.getLength(), "RECEBIDO", response);
            System.out.println("← " + response + "\n");
            
        } catch (SocketTimeoutException e) {
            System.out.println("⚠ Timeout ao aguardar resposta\n");
        } catch (Exception e) {
            System.err.println("Erro ao receber resposta: " + e.getMessage());
        }
    }
    
    private void logMessage(int size, String action, String content) {
        String timestamp = LocalDateTime.now().format(formatter);
        String logEntry = String.format("[%s] %s - Servidor: %s:%d, Tamanho: %d bytes, Conteúdo: %s",
                                       timestamp, action, serverAddress.getHostAddress(), 
                                       serverPort, size, content);
        
        // Salva em arquivo de log
        try (FileWriter fw = new FileWriter("udp_client.log", true);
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
        try {
            Scanner scanner = new Scanner(System.in);
            System.out.print("Digite o IP do servidor (ou Enter para localhost): ");
            String host = scanner.nextLine();
            if (host.isEmpty()) {
                host = "localhost";
            }
            
            System.out.print("Digite a porta do servidor (ou Enter para 9876): ");
            String portStr = scanner.nextLine();
            int port = portStr.isEmpty() ? 9876 : Integer.parseInt(portStr);
            
            scanner.close();
            
            UDPClient client = new UDPClient(host, port, 5000, 3);
            client.start();
            
        } catch (Exception e) {
            System.err.println("Erro: " + e.getMessage());
        }
    }
}