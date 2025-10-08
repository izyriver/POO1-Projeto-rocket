
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.io.Serializable;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.Scanner;
import java.util.concurrent.ConcurrentHashMap;


public class DesafioSocketUnico {
    public static void main(String[] args) {
        if (args.length > 0) {
            if (args[0].equalsIgnoreCase("server")) {
                System.out.println("--- INICIANDO MÓDULO SERVIDOR ---");
                ServidorSocket.main(args);
                return;
            } else if (args[0].equalsIgnoreCase("client")) {
                System.out.println("--- INICIANDO MÓDULO CLIENTE ---");
                ClienteSocket.main(args);
                return;
            }
        }

        System.out.println("Argumento inválido. Use 'server' ou 'client'.");
        System.out.println("Exemplo para iniciar o servidor: java DesafioSocketUnico server");
        System.out.println("Exemplo para iniciar o cliente:  java DesafioSocketUnico client");
    }
}


class Evento implements Serializable {
    private final String descricao;
    private final String local;
    private final ZonedDateTime dataEvento;
    private final ZonedDateTime dataCadastro;

    public Evento(String descricao, String local, ZonedDateTime dataEvento, ZonedDateTime dataCadastro) {
        this.descricao = descricao;
        this.local = local;
        this.dataEvento = dataEvento;
        this.dataCadastro = dataCadastro;
    }

    public String getDescricao() {
        return descricao;
    }

    public String toString(String fusoId) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss z");
        ZonedDateTime dataEventoFormatada = this.dataEvento;

        if (fusoId != null && !fusoId.trim().isEmpty()) {
            try {
                ZoneId zona = ZoneId.of(fusoId);
                dataEventoFormatada = this.dataEvento.withZoneSameInstant(zona);
            } catch (Exception e) {
                System.out.println("[Servidor] Fuso horário inválido recebido: " + fusoId + ". Usando o fuso original.");
            }
        }

        return "Evento { " +
                "Descrição: '" + descricao + '\'' +
                ", Local: '" + local + '\'' +
                ", Data do Evento: '" + dataEventoFormatada.format(formatter) + '\'' +
                ", Data de Cadastro: '" + dataCadastro.format(formatter) + '\'' +
                " }";
    }

    @Override
    public String toString() {
        return toString(null);
    }
}


class ServidorSocket {
    private static final Map<String, Evento> eventos = new ConcurrentHashMap<>();

    public static void main(String[] args) {
        try (ServerSocket servidor = new ServerSocket(7000)) {
            System.out.println("✅ Servidor iniciado na porta 7000. Aguardando conexões...");
            while (true) {
                try (Socket conexao = servidor.accept()) {
                    System.out.println("\nCliente conectado: " + conexao.getInetAddress().getHostAddress());
                    try (BufferedReader entrada = new BufferedReader(new InputStreamReader(conexao.getInputStream()))) {
                        String mensagem;
                        while ((mensagem = entrada.readLine()) != null && !"sair".equalsIgnoreCase(mensagem)) {
                            System.out.println("\nComando recebido do cliente: " + mensagem);
                            processarComando(mensagem);
                        }
                    }
                    System.out.println("Cliente desconectado: " + conexao.getInetAddress().getHostAddress());
                } catch (IOException e) {
                    System.err.println("Erro na comunicação com o cliente: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            System.err.println("❌ Erro ao iniciar o servidor: " + e.getMessage());
        }
    }

    private static void processarComando(String comando) {
        String[] partes = comando.split(";", -1);
        String acao = partes.length > 0 ? partes[0].toUpperCase() : "";

        switch (acao) {
            case "CRIAR":
                if (partes.length == 4) criarEvento(partes[1], partes[2], partes[3]);
                else System.out.println("[Servidor] Comando 'CRIAR' mal formatado.");
                break;
            case "LISTAR":
                if (partes.length == 2) {
                    System.out.println("\n--- LISTA DE EVENTOS (FUSO: " + partes[1] + ") ---");
                    listarEventos(partes[1]);
                } else System.out.println("[Servidor] Comando 'LISTAR' mal formatado.");
                break;
            default:
                System.out.println("[Servidor] Comando desconhecido: " + acao);
                break;
        }
    }

    private static void criarEvento(String descricao, String local, String dataStr) {
        if (eventos.containsKey(descricao)) {
            System.out.println("[Servidor] ⚠️ Erro: Evento com a descrição '" + descricao + "' já existe.");
            return;
        }
        try {
            ZonedDateTime dataEvento = ZonedDateTime.parse(dataStr);
            ZonedDateTime dataCadastro = ZonedDateTime.now();
            Evento novoEvento = new Evento(descricao, local, dataEvento, dataCadastro);
            eventos.put(descricao, novoEvento);
            System.out.println("[Servidor] ✅ Evento '" + descricao + "' cadastrado com sucesso!");
            System.out.println("\n--- LISTA ATUALIZADA DE EVENTOS ---");
            listarEventos(null);
        } catch (Exception e) {
            System.err.println("[Servidor] ❌ Erro ao processar dados do evento: " + e.getMessage());
        }
    }

    private static void listarEventos(String fusoId) {
        if (eventos.isEmpty()) {
            System.out.println("Nenhum evento cadastrado.");
            return;
        }
        for (Evento evento : eventos.values()) {
            System.out.println(evento.toString(fusoId));
        }
    }
}


class ClienteSocket {
    public static void main(String[] args) {
        final String HOST = "127.0.0.1";
        final int PORTA = 7000;

        try (Socket cliente = new Socket(HOST, PORTA);
             PrintStream saida = new PrintStream(cliente.getOutputStream());
             Scanner entradaTeclado = new Scanner(System.in)) {

            System.out.println("✅ Conectado ao servidor em " + HOST + ":" + PORTA);
            String opcao;
            do {
                exibirMenu();
                opcao = entradaTeclado.nextLine();
                switch (opcao) {
                    case "1":
                        enviarDadosCriacaoEvento(entradaTeclado, saida);
                        break;
                    case "2":
                        enviarComandoListar(entradaTeclado, saida);
                        break;
                    case "3":
                        System.out.println("Encerrando conexão...");
                        saida.println("sair");
                        break;
                    default:
                        System.out.println("Opção inválida. Tente novamente.");
                        break;
                }
            } while (!"3".equals(opcao));

        } catch (IOException e) {
            System.err.println("❌ Erro de conexão com o servidor: " + e.getMessage());
        }
        System.out.println("Cliente finalizado.");
    }

    private static void exibirMenu() {
        System.out.println("\n--- MENU DE OPÇÕES ---");
        System.out.println("1. Cadastrar novo evento");
        System.out.println("2. Listar eventos (no servidor) com fuso horário específico");
        System.out.println("3. Sair");
        System.out.print("Escolha uma opção: ");
    }

    private static void enviarDadosCriacaoEvento(Scanner scanner, PrintStream saida) {
        System.out.print("Digite a descrição do evento: ");
        String descricao = scanner.nextLine();
        System.out.print("Digite o local do evento: ");
        String local = scanner.nextLine();
        ZonedDateTime dataEvento = null;
        while (dataEvento == null) {
            try {
                System.out.print("Digite a data do evento (formato AAAA-MM-DD): ");
                String data = scanner.nextLine();
                System.out.print("Digite a hora do evento (formato HH:MM): ");
                String hora = scanner.nextLine();
                System.out.print("Digite o fuso horário (ex: America/Sao_Paulo, Europe/London): ");
                String fuso = scanner.nextLine();
                
                ZoneId zoneId = ZoneId.of(fuso);
                LocalDateTime ldt = LocalDateTime.parse(data + "T" + hora);
                dataEvento = ZonedDateTime.of(ldt, zoneId);
            } catch (DateTimeParseException e) {
                System.err.println("Formato de data ou hora inválido. Tente novamente.");
            } catch (Exception e) {
                System.err.println("Fuso horário inválido. Ex: 'America/Sao_Paulo'. Tente novamente.");
            }
        }
        String mensagem = String.format("CRIAR;%s;%s;%s", descricao, local, dataEvento.toString());
        saida.println(mensagem);
        System.out.println("Dados do evento enviados ao servidor.");
    }

    private static void enviarComandoListar(Scanner scanner, PrintStream saida) {
        System.out.print("Digite o fuso horário para visualização no servidor (ex: UTC, America/New_York): ");
        String fuso = scanner.nextLine();
        String mensagem = String.format("LISTAR;%s", fuso);
        saida.println(mensagem);
        System.out.println("Comando para listar eventos enviado ao servidor.");
    }
}