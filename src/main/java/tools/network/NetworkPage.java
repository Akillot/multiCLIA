package tools.network;

import core.Page;
import core.Platform;
import core.app.Action;
import core.app.Command;
import core.app.Param;
import core.ProcessText;
import java.time.Duration;

import java.util.List;
import org.jetbrains.annotations.NotNull;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static core.ui.configs.DisplayManager.readLine;
import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.DisplayManager.clearTerminal;
import static core.CommandManager.*;
import static core.ui.configs.DisplayManager.displayLogo;
import static core.ui.configs.TextConfigs.*;
import static java.lang.System.out;
import static tools.network.HttpRequestTester.displayHttpTesting;

public class NetworkPage extends Page {

    public NetworkPage() {
        super("network", "Network", "IP, port scan, ping, traceroute, DNS, HTTP tester");
    }

    @Override
    public List<Command> commands() {
        return List.of(
                Command.of("ip", "Your local and public IP address and its location", NetworkPage::displayUserIp),
                Command.of("ports", "Scan open ports of a host", NetworkPage::scanPorts),
                Command.of("ping", "Ping a host", NetworkPage::pingHost),
                Command.of("trace", "Trace the route to a host", NetworkPage::traceRout),
                Command.of("dns", "Look up DNS records", NetworkPage::nsLookUp),
                Command.of("http", "Send an HTTP request and see the answer", HttpRequestTester::displayHttpTesting),
                Command.of("stats", "Open network connections", NetworkPage::netStat),
                Command.of("interfaces", "Network interfaces of this computer", NetworkPage::displayNetworkInterfaces));
    }

    @Override
    public List<Action> actions() {
        return List.of(
                new Action("ip", "Local and public IP address and its approximate location", List.of(),
                        args -> IpLocation.report(InetAddress.getLocalHost().getHostAddress(), IpLocation.lookupWithIp())),
                new Action("ports", "Open TCP ports of this computer", List.of(),
                        args -> PortScanner.describe(PortScanner.scanThisComputer())),
                new Action("ping", "Ping a host 4 times", List.of(HOST),
                        args -> ProcessText.run(Platform.ping(ProcessText.requireHost(args.require("host"))), Duration.ofSeconds(30))),
                new Action("trace", "Trace the route to a host", List.of(HOST),
                        args -> ProcessText.run(Platform.traceRoute(ProcessText.requireHost(args.require("host"))), Duration.ofSeconds(90))),
                new Action("dns", "Look up the DNS records of a host", List.of(HOST),
                        args -> ProcessText.run(List.of("nslookup", ProcessText.requireHost(args.require("host"))), Duration.ofSeconds(30))),
                new Action("interfaces", "Network interfaces of this computer", List.of(),
                        args -> NetworkInfo.interfaces()),
                new Action("stats", "Open network connections (netstat)", List.of(),
                        args -> ProcessText.run(List.of("netstat", "-an"), Duration.ofSeconds(30))),
                new Action("http", "Send a GET request and show the answer",
                        List.of(Param.required("url", "Full address, e.g. https://example.com")),
                        args -> NetworkInfo.get(args.require("url"))));
    }

    private static final Param HOST = Param.required("host", "Host name or address, e.g. example.com");

    private static final String[] NETWORK_ASCII_LOGO = {
            "╔══════════════════════════════════════════════════════════════════╗",
            "║                                                                  ║",
            "║  ███╗   ██╗███████╗████████╗██╗    ██╗ ██████╗ ██████╗ ██╗  ██╗  ║",
            "║  ████╗  ██║██╔════╝╚══██╔══╝██║    ██║██╔═══██╗██╔══██╗██║ ██╔╝  ║",
            "║  ██╔██╗ ██║█████╗     ██║   ██║ █╗ ██║██║   ██║██████╔╝█████╔╝   ║",
            "║  ██║╚██╗██║██╔══╝     ██║   ██║███╗██║██║   ██║██╔══██╗██╔═██╗   ║",
            "║  ██║ ╚████║███████╗   ██║   ╚███╔███╔╝╚██████╔╝██║  ██║██║  ██╗  ║",
            "║  ╚═╝  ╚═══╝╚══════╝   ╚═╝    ╚══╝╚══╝  ╚═════╝ ╚═╝  ╚═╝╚═╝  ╚═╝  ║",
            "║                                                                  ║",
            "╚══════════════════════════════════════════════════════════════════╝"
    };


    @Override
    protected void drawPage() {
        marginBorder(1, 2);
        clearTerminal();
        displayLogo(getDefaultTextAlignment(), NETWORK_ASCII_LOGO);
        insertControlChars('n',1);

        displayListOfCommands();
    }

    private static void displayUserIp() {
        try {
            insertControlChars('n',1);
            InetAddress localHost = InetAddress.getLocalHost();
            message("Your local IP: " + getColor(getMainColor())
                    + localHost,
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::print);

            httpRequest("https://api.ipify.org?format=json",
                    "GET",
                    "Your external IP: " + getColor(getMainColor()),
                    "ip",
                    null);

            displayIpLocation();
            insertControlChars('n',1);
        } catch (UnknownHostException e) {
            message("IP is undefined",
                    getRejectionColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::print);

            message("Status: " + getColor(getRejectionColor()) + "x",
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::print);
        }
    }

    private static void displayIpLocation() {
        try {
            message("IP location: " + getColor(getMainColor()) + IpLocation.lookup().describe()
                            + getColor(getLayoutColor()) + " (where your internet provider is, not always where you are)",
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::print);
        } catch (IOException e) {
            message("IP location: " + getColor(getRejectionColor()) + e.getMessage(),
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::print);
        }
    }

    private static void scanPorts() {
        insertControlChars('n', 1);
        slowMotionText(getDefaultDelay(),
                getDefaultTextAlignment(),
                false,
                getColor(getLayoutColor()) + "Scanning open ports of this computer from " + PortScanner.FIRST_PORT
                        + " to " + PortScanner.LAST_PORT + "...", "");
        insertControlChars('n', 2);

        try {
            List<PortScanner.OpenPort> open = PortScanner.scanThisComputer();
            for (PortScanner.OpenPort port : open) {
                message("· Port " + getColor(getMainColor()) + port.port()
                                + getColor(getLayoutColor()) + " [" + getColor(getAcceptanceColor())
                                + "OPEN" + getColor(getLayoutColor()) + "] - " + port.service(),
                        getLayoutColor(),
                        getDefaultTextAlignment(),
                        getDefaultDelay(),
                        out::print);
            }
            insertControlChars('n', 1);
            message(open.isEmpty() ? "No open ports found." : "Scanning completed: " + open.size() + " open.",
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::println);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }


    private static void pingHost() {processCommandWithHostInput(Platform::ping);}
    private static void traceRout(){processCommandWithHostInput(Platform::traceRoute);}
    private static void nsLookUp(){processCommandWithHostInput(host -> List.of("nslookup", host));}

    private static void netStat() {
        try {
            insertControlChars('n', 1);
            while(true) {
                message("BIG AMOUNT OF DATA, BE READY",
                        220, getDefaultTextAlignment(),
                        getDefaultDelay(),
                        out::println);

                displayConfirmation("Enter", "y", "+",
                        "to open and", "n", "-", "to skip",
                        getAcceptanceColor(),
                        getRejectionColor(),
                        getLayoutColor(),
                        getDefaultTextAlignment());

                out.print(alignment(getDefaultTextAlignment()) + getColor(getLayoutColor()) + "Choice: ");
                String choice = readLine().toLowerCase();
                insertControlChars('n', 1);

                if (choice.equals("y") || choice.equals("+")) {
                    executeTerminalCommand(List.of("netstat", "-an"));
                    return;
                }

                else if (choice.equals("n") || choice.equals("-")) {
                    insertControlChars('n', 1);
                    return;
                } else out.print("");
            }
        }
        catch(Exception e) {
            message("Error: " + e.getMessage(),
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::print);
        }
    }

    private static void displayNetworkInterfaces() {
        try {
            insertControlChars('n', 1);
            message("Network Interfaces:",
                    getLayoutColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::println);

            Enumeration<NetworkInterface> networkInterfaces = NetworkInterface.getNetworkInterfaces();
            while (networkInterfaces.hasMoreElements()) {
                NetworkInterface netInterface = networkInterfaces.nextElement();

                if (!netInterface.isUp()) continue;
                message("·  " + getColor(getMainColor())
                                + netInterface.getDisplayName() + getColor(getLayoutColor()),
                        getLayoutColor(),
                        getDefaultTextAlignment(),
                        getDefaultDelay(),
                        out::print);

                byte[] mac = netInterface.getHardwareAddress();
                if (mac != null) {
                    StringBuilder macAddress = new StringBuilder();
                    for (int i = 0; i < mac.length; i++) {
                        macAddress.append(String.format("%02X%s", mac[i], (i < mac.length - 1) ? "-" : ""));
                    }
                    message("   MAC: " + getColor(getMainColor()) + macAddress + getColor(getLayoutColor()),
                            getLayoutColor(),
                            getDefaultTextAlignment(),
                            getDefaultDelay(),
                            out::print);
                } else {
                    message("   MAC: " + getBackColor(getRejectionColor())
                                    + getColor(getLayoutColor()) + " N/A " + getColor(getLayoutColor()),
                            getLayoutColor(),
                            getDefaultTextAlignment(),
                            getDefaultDelay(),
                            out::print);
                }

                Enumeration<InetAddress> inetAddresses = netInterface.getInetAddresses();
                while (inetAddresses.hasMoreElements()) {
                    InetAddress address = inetAddresses.nextElement();
                    String addressType = address instanceof Inet4Address ? "IPv4" : "IPv6";
                    message("   " + addressType + ": " + getColor(getMainColor())
                                    + address.getHostAddress() + getColor(getLayoutColor()),
                            getLayoutColor(),
                            getDefaultTextAlignment(),
                            getDefaultDelay(),
                            out::print);
                }

                message("   MTU: " + getColor(getMainColor()) + netInterface.getMTU() + getColor(getLayoutColor()),
                        getLayoutColor(),
                        getDefaultTextAlignment(),
                        getDefaultDelay(),
                        out::print);

                message("   Loopback: " + getColor(getMainColor()) + netInterface.isLoopback()
                                + getColor(getLayoutColor()),
                        getLayoutColor(),
                        getDefaultTextAlignment(),
                        getDefaultDelay(),
                        out::print);

                message("   Point-to-point: " + getColor(getMainColor()) + netInterface.isPointToPoint()
                                + getColor(getLayoutColor()),
                        getLayoutColor(),
                        getDefaultTextAlignment(),
                        getDefaultDelay(),
                        out::print);

                message("   Virtual: " + getColor(getMainColor()) + netInterface.isVirtual()
                                + getColor(getLayoutColor()),
                        getLayoutColor(),
                        getDefaultTextAlignment(),
                        getDefaultDelay(),
                        out::print);

                insertControlChars('n', 1);
            }
        } catch (SocketException e) {
            message("Error retrieving network interfaces: " + e.getMessage(),
                    getRejectionColor(),
                    getDefaultTextAlignment(),
                    getDefaultDelay(),
                    out::println);
        }
    }
}