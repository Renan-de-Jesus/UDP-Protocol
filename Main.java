import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        
        System.out.println("╔════════════════════════════════╗");
        System.out.println("║    PROTOCOLO UDP - JAVA        ║");
        System.out.println("╚════════════════════════════════╝\n");
        System.out.println("1. Iniciar Servidor");
        System.out.println("2. Iniciar Cliente");
        System.out.print("\nEscolha uma opção: ");
        
        String choice = scanner.nextLine();
        
        if (choice.equals("1")) {
            System.out.print("Digite a porta (ou Enter para 9876): ");
            String portStr = scanner.nextLine();
            int port = portStr.isEmpty() ? 9876 : Integer.parseInt(portStr);
            
            UDPServer server = new UDPServer(port, 5000, 3);
            server.start();
        } else if (choice.equals("2")) {
            try {
                System.out.print("Digite o IP do servidor (ou Enter para localhost): ");
                String host = scanner.nextLine();
                if (host.isEmpty()) {
                    host = "localhost";
                }
                
                System.out.print("Digite a porta do servidor (ou Enter para 9876): ");
                String portStr = scanner.nextLine();
                int port = portStr.isEmpty() ? 9876 : Integer.parseInt(portStr);
                
                UDPClient client = new UDPClient(host, port, 5000, 3);
                client.start();
            } catch (Exception e) {
                System.err.println("Erro: " + e.getMessage());
            }
        } else {
            System.out.println("Opção inválida!");
        }
        
        scanner.close();
    }
}