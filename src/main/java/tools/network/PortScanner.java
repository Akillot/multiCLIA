package tools.network;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public final class PortScanner {

    public static final int FIRST_PORT = 1;
    public static final int LAST_PORT = 65_535;
    static final int THREADS = 100;
    static final int TIMEOUT_MILLIS = 200;
    private static final Map<Integer, String> SERVICES = knownServices();

    public record OpenPort(int port, String service) {}

    private PortScanner() {}

    public static List<OpenPort> scanThisComputer() throws InterruptedException {
        return scan(InetAddress.getLoopbackAddress(), FIRST_PORT, LAST_PORT);
    }

    public static List<OpenPort> scan(InetAddress host, int from, int to) throws InterruptedException {
        if (from < FIRST_PORT || to > LAST_PORT || from > to) {
            throw new IllegalArgumentException("Ports must be from " + FIRST_PORT + " to " + LAST_PORT + ", got " + from + "-" + to);
        }
        ExecutorService executor = Executors.newFixedThreadPool(THREADS);
        try {
            List<Callable<Optional<OpenPort>>> tasks = new ArrayList<>();
            for (int port = from; port <= to; port++) {
                int current = port;
                tasks.add(() -> probe(host, current));
            }

            List<OpenPort> open = new ArrayList<>();
            for (Future<Optional<OpenPort>> result : executor.invokeAll(tasks)) {
                try {
                    result.get().ifPresent(open::add);
                } catch (ExecutionException ignored) {
                }
            }
            open.sort(Comparator.comparingInt(OpenPort::port));
            return open;
        } finally {
            executor.shutdownNow();
        }
    }

    public static String describe(List<OpenPort> open) {
        if (open.isEmpty()) return "No open TCP ports on this computer";
        List<String> lines = new ArrayList<>();
        for (OpenPort port : open) lines.add(port.port() + " " + port.service());
        return String.join("\n", lines);
    }

    public static String serviceOf(int port) {
        return SERVICES.getOrDefault(port, "Unknown");
    }

    private static Optional<OpenPort> probe(InetAddress host, int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), TIMEOUT_MILLIS);
            return Optional.of(new OpenPort(port, serviceOf(port)));
        } catch (IOException closed) {
            return Optional.empty();
        }
    }

    private static Map<Integer, String> knownServices() {
        Map<Integer, String> commonPorts = new HashMap<>();
        commonPorts.put(20, "FTP (Data)");
        commonPorts.put(21, "FTP (Control)");
        commonPorts.put(22, "SSH");
        commonPorts.put(23, "Telnet");
        commonPorts.put(25, "SMTP");
        commonPorts.put(53, "DNS");
        commonPorts.put(67, "DHCP Server");
        commonPorts.put(68, "DHCP Client");
        commonPorts.put(69, "TFTP");
        commonPorts.put(80, "HTTP");
        commonPorts.put(110, "POP3");
        commonPorts.put(123, "NTP");
        commonPorts.put(137, "NetBIOS Name Service");
        commonPorts.put(138, "NetBIOS Datagram Service");
        commonPorts.put(139, "NetBIOS Session Service");
        commonPorts.put(143, "IMAP");
        commonPorts.put(161, "SNMP");
        commonPorts.put(162, "SNMP Trap");
        commonPorts.put(179, "BGP");
        commonPorts.put(194, "IRC");
        commonPorts.put(389, "LDAP");
        commonPorts.put(443, "HTTPS");
        commonPorts.put(445, "SMB");
        commonPorts.put(465, "SMTPS");
        commonPorts.put(514, "Syslog");
        commonPorts.put(515, "LPD");
        commonPorts.put(587, "SMTP (Submission)");
        commonPorts.put(636, "LDAPS");
        commonPorts.put(873, "rsync");
        commonPorts.put(990, "FTPS");
        commonPorts.put(993, "IMAPS");
        commonPorts.put(995, "POP3S");
        commonPorts.put(1080, "SOCKS Proxy");
        commonPorts.put(1194, "OpenVPN");
        commonPorts.put(1433, "Microsoft SQL Server");
        commonPorts.put(1521, "Oracle DB");
        commonPorts.put(1723, "PPTP");
        commonPorts.put(2049, "NFS");
        commonPorts.put(2082, "cPanel");
        commonPorts.put(2083, "cPanel (SSL)");
        commonPorts.put(2086, "WHM");
        commonPorts.put(2087, "WHM (SSL)");
        commonPorts.put(2095, "Webmail");
        commonPorts.put(2096, "Webmail (SSL)");
        commonPorts.put(2181, "ZooKeeper");
        commonPorts.put(2375, "Docker");
        commonPorts.put(2376, "Docker (SSL)");
        commonPorts.put(3000, "Node.js");
        commonPorts.put(3306, "MySQL");
        commonPorts.put(3389, "Remote Desktop");
        commonPorts.put(3690, "SVN");
        commonPorts.put(4333, "mSQL");
        commonPorts.put(4369, "EPMD (Erlang)");
        commonPorts.put(4789, "VXLAN");
        commonPorts.put(4848, "GlassFish");
        commonPorts.put(5000, "UPnP");
        commonPorts.put(5001, "Synergy");
        commonPorts.put(5060, "SIP");
        commonPorts.put(5061, "SIP (TLS)");
        commonPorts.put(5432, "PostgreSQL");
        commonPorts.put(5601, "Kibana");
        commonPorts.put(5672, "AMQP");
        commonPorts.put(5900, "VNC");
        commonPorts.put(5938, "TeamViewer");
        commonPorts.put(5984, "CouchDB");
        commonPorts.put(6379, "Redis");
        commonPorts.put(6443, "Kubernetes API");
        commonPorts.put(6660, "IRC");
        commonPorts.put(6881, "BitTorrent");
        commonPorts.put(6969, "BitTorrent Tracker");
        commonPorts.put(8000, "HTTP Alt");
        commonPorts.put(8008, "HTTP Alt 2");
        commonPorts.put(8080, "HTTP Proxy");
        commonPorts.put(8081, "HTTP Proxy Alt");
        commonPorts.put(8088, "cPanel Alternate");
        commonPorts.put(8443, "HTTPS Alt");
        commonPorts.put(8888, "HTTP Alt 3");
        commonPorts.put(9000, "PHP-FPM");
        commonPorts.put(9001, "Tor");
        commonPorts.put(9042, "Cassandra");
        commonPorts.put(9090, "Prometheus");
        commonPorts.put(9092, "Kafka");
        commonPorts.put(9100, "Printer (RAW)");
        commonPorts.put(9200, "Elasticsearch");
        commonPorts.put(9300, "Elasticsearch Cluster");
        commonPorts.put(9418, "Git");
        commonPorts.put(9999, "JIRA");
        commonPorts.put(10000, "Webmin");
        commonPorts.put(11211, "Memcached");
        commonPorts.put(27017, "MongoDB");
        commonPorts.put(27018, "MongoDB Shard");
        commonPorts.put(28015, "RethinkDB");
        commonPorts.put(32400, "Plex");
        commonPorts.put(49152, "Windows RPC");
        return Map.copyOf(commonPorts);
    }
}
