import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.awt.Desktop;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.Scanner;

/*
 * Smart Parking Slot Assignment System  (Java + Web terminal, 12 slots)
 *
 * Just press Run in VS Code (or: java SmartParkingServer)
 *   -> starts the website at http://localhost:8080 and opens your browser.
 * Terminal-only mode  :  java SmartParkingServer console
 *
 * Both modes use the SAME Java logic (execute method).
 * The website (index.html, same folder) only sends commands to this program.
 *
 * Slot sizes: 1 = Small (Bike), 2 = Medium (Car), 3 = Large (Truck)
 * Smart rule: smallest free slot that fits, nearest (lowest number) first.
 */

class ParkingSlot {
    int slotNumber;
    int size;
    String vehicleNumber = "";
    int vehicleType = 0;

    ParkingSlot(int slotNumber, int size) {
        this.slotNumber = slotNumber;
        this.size = size;
    }

    boolean isOccupied() {
        return vehicleType != 0;
    }
}

public class SmartParkingWebApp {

    static final int TOTAL_SLOTS = 12;
    static ParkingSlot[] slots = new ParkingSlot[TOTAL_SLOTS];
    static int[] hourlyRate = {0, 10, 20, 40};
    static String[] sizeNames = {"", "Small", "Medium", "Large"};
    static String[] typeNames = {"", "Bike", "Car", "Truck"};
    static int totalEarnings = 0;

    // slots 1-4 small, 5-10 medium, 11-12 large
    static void createSlots() {
        for (int i = 0; i < TOTAL_SLOTS; i++) {
            int size = 2;
            if (i < 4) size = 1;
            else if (i >= 10) size = 3;
            slots[i] = new ParkingSlot(i + 1, size);
        }
    }

    static int findVehicle(String number) {
        for (int i = 0; i < TOTAL_SLOTS; i++) {
            if (slots[i].isOccupied() && slots[i].vehicleNumber.equalsIgnoreCase(number)) return i;
        }
        return -1;
    }

    static int findBestSlot(int type) {
        for (int size = type; size <= 3; size++) {
            for (int i = 0; i < TOTAL_SLOTS; i++) {
                if (!slots[i].isOccupied() && slots[i].size == size) return i;
            }
        }
        return -1;
    }

    static int typeFromWord(String w) {
        if (w.equalsIgnoreCase("bike")) return 1;
        if (w.equalsIgnoreCase("car")) return 2;
        if (w.equalsIgnoreCase("truck")) return 3;
        return 0;
    }

    // ---------- the one method that runs every command ----------
    static synchronized String execute(String line) {
        String[] p = line.trim().split("\\s+");
        String cmd = p[0].toLowerCase();

        if (cmd.equals("")) return "";

        if (cmd.equals("help")) {
            return "Commands:\n"
                + "  park <number> <bike|car|truck>\n"
                + "  remove <number> <hours>\n"
                + "  search <number>\n"
                + "  slots\n"
                + "  summary\n"
                + "  clear / exit";
        }

        if (cmd.equals("park")) {
            if (p.length < 3 || typeFromWord(p[2]) == 0) return "Usage: park <number> <bike|car|truck>";
            if (findVehicle(p[1]) != -1) return "That vehicle is already parked.";
            int type = typeFromWord(p[2]);
            int i = findBestSlot(type);
            if (i == -1) return "Sorry, no suitable slot is free right now.";
            slots[i].vehicleNumber = p[1].toUpperCase();
            slots[i].vehicleType = type;
            return "Slot assigned: #" + slots[i].slotNumber + " (" + sizeNames[slots[i].size]
                + ") for " + typeNames[type] + " " + slots[i].vehicleNumber;
        }

        if (cmd.equals("remove")) {
            if (p.length < 2) return "Usage: remove <number> <hours>";
            int i = findVehicle(p[1]);
            if (i == -1) return "Vehicle not found.";
            int hours = 1;
            if (p.length > 2) {
                try { hours = Integer.parseInt(p[2]); } catch (NumberFormatException e) { hours = 1; }
            }
            if (hours < 1) hours = 1;
            int rate = hourlyRate[slots[i].vehicleType];
            int fee = hours * rate;
            totalEarnings += fee;
            String bill = "---------- BILL ----------\n"
                + "Vehicle : " + slots[i].vehicleNumber + " (" + typeNames[slots[i].vehicleType] + ")\n"
                + "Slot    : #" + slots[i].slotNumber + "\n"
                + "Hours   : " + hours + "\n"
                + "Rate    : Rs." + rate + "/hour\n"
                + "Total   : Rs." + fee + "\n"
                + "--------------------------";
            slots[i].vehicleNumber = "";
            slots[i].vehicleType = 0;
            return bill;
        }

        if (cmd.equals("search")) {
            if (p.length < 2) return "Usage: search <number>";
            int i = findVehicle(p[1]);
            if (i == -1) return "Vehicle not found in the parking.";
            return "Vehicle " + slots[i].vehicleNumber + " is parked at slot #" + slots[i].slotNumber;
        }

        if (cmd.equals("slots")) {
            String s = "Slot | Size   | Status   | Vehicle";
            for (int i = 0; i < TOTAL_SLOTS; i++) {
                ParkingSlot k = slots[i];
                s += "\n" + (k.slotNumber < 10 ? " " : "") + k.slotNumber + "   | "
                    + (sizeNames[k.size] + "      ").substring(0, 6) + " | "
                    + (k.isOccupied() ? "Occupied" : "Free    ") + " | "
                    + (k.isOccupied() ? k.vehicleNumber + " (" + typeNames[k.vehicleType] + ")" : "-");
            }
            return s;
        }

        if (cmd.equals("summary")) {
            int[] freeBySize = new int[4];
            int free = 0;
            for (int i = 0; i < TOTAL_SLOTS; i++) {
                if (!slots[i].isOccupied()) { free++; freeBySize[slots[i].size]++; }
            }
            return "Total slots    : " + TOTAL_SLOTS + "\n"
                + "Occupied       : " + (TOTAL_SLOTS - free) + "\n"
                + "Free           : " + free + "\n"
                + "  Small free   : " + freeBySize[1] + "\n"
                + "  Medium free  : " + freeBySize[2] + "\n"
                + "  Large free   : " + freeBySize[3] + "\n"
                + "Total earnings : Rs." + totalEarnings;
        }

        return "Unknown command. Type help.";
    }

    // one line per slot: number,size,vehicleNumber,vehicleType  (used by the website grid)
    static synchronized String stateText() {
        String s = "";
        for (int i = 0; i < TOTAL_SLOTS; i++) {
            s += slots[i].slotNumber + "," + slots[i].size + ","
                + slots[i].vehicleNumber + "," + slots[i].vehicleType + "\n";
        }
        return s;
    }

    // ---------- console mode ----------
    static void runConsole() {
        Scanner sc = new Scanner(System.in);
        System.out.println("===== SMART PARKING SYSTEM (" + TOTAL_SLOTS + " slots) =====");
        System.out.println("Type help to see commands.");
        while (true) {
            System.out.print("parking> ");
            if (!sc.hasNextLine()) break;
            String line = sc.nextLine();
            if (line.trim().equalsIgnoreCase("exit")) break;
            if (line.trim().equalsIgnoreCase("clear")) {
                for (int i = 0; i < 40; i++) System.out.println();
                continue;
            }
            System.out.println(execute(line));
        }
        System.out.println("Thank you! Goodbye.");
    }

    // ---------- web mode ----------
    static void send(HttpExchange ex, int code, String type, byte[] data) throws Exception {
        ex.getResponseHeaders().add("Content-Type", type);
        ex.sendResponseHeaders(code, data.length);
        OutputStream os = ex.getResponseBody();
        os.write(data);
        os.close();
    }

    static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] chunk = new byte[1024];
        int n;
        while ((n = in.read(chunk)) != -1) buf.write(chunk, 0, n);
        return buf.toByteArray();
    }

    // looks for index.html in the current folder, then next to the .class/.java file
    static File findIndexFile() {
        File f = new File("index.html");
        if (f.exists()) return f;
        try {
            File here = new File(SmartParkingWebApp.class.getProtectionDomain()
                .getCodeSource().getLocation().toURI());
            if (here.isFile()) here = here.getParentFile();
            for (int i = 0; i < 3 && here != null; i++) {
                File g = new File(here, "index.html");
                if (g.exists()) return g;
                here = here.getParentFile();
            }
        } catch (Exception e) { }
        return null;
    }

    static void runWeb() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);

        server.createContext("/", ex -> {
            try {
                File f = findIndexFile();
                if (f == null) {
                    send(ex, 404, "text/plain", "index.html not found. Keep it in the same folder as SmartParkingServer.java".getBytes("UTF-8"));
                } else {
                    FileInputStream in = new FileInputStream(f);
                    byte[] data = readAll(in);
                    in.close();
                    send(ex, 200, "text/html; charset=UTF-8", data);
                }
            } catch (Exception e) { e.printStackTrace(); }
        });

        server.createContext("/cmd", ex -> {
            try {
                String line = new String(readAll(ex.getRequestBody()), "UTF-8");
                send(ex, 200, "text/plain; charset=UTF-8", execute(line).getBytes("UTF-8"));
            } catch (Exception e) { e.printStackTrace(); }
        });

        server.createContext("/state", ex -> {
            try {
                send(ex, 200, "text/plain; charset=UTF-8", stateText().getBytes("UTF-8"));
            } catch (Exception e) { e.printStackTrace(); }
        });

        server.start();
        System.out.println("Smart Parking running. Open http://localhost:8080 in your browser.");
        System.out.println("Press Ctrl+C to stop.");
        if (findIndexFile() == null) {
            System.out.println("WARNING: index.html not found. Put it in the same folder as this file.");
        }
        try {
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(new URI("http://localhost:8080"));
        } catch (Exception e) {
            System.out.println("Could not open the browser automatically. Open the link above yourself.");
        }
    }

    public static void main(String[] args) throws Exception {
        createSlots();
        if (args.length > 0 && args[0].equalsIgnoreCase("console")) runConsole();
        else runWeb();
    }
}
