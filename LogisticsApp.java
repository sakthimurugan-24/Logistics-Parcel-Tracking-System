package assign2;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.UUID;
public class LogisticsApp {
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    static class ProofOfDelivery {
        private final LocalDateTime timestamp;
        private final String confirmationType; 
        private final String value;
        public ProofOfDelivery(String confirmationType, String value) {
            this.timestamp = LocalDateTime.now();
            this.confirmationType = confirmationType;
            this.value = value;
        }
        @Override
        public String toString() {
            return String.format("PoD (%s): %s at %s", 
                confirmationType, value, timestamp.format(FORMATTER));
        }
    }
    static class ScanEvent {
        private final LocalDateTime timestamp;
        private final String hubId;
        private final String status; 
        public ScanEvent(String hubId, String status) {
            this.timestamp = LocalDateTime.now();
            this.hubId = hubId;
            this.status = status;
        }
        public String getHubId() { return hubId; }
        public String getStatus() { return status; }
        @Override
        public String toString() {
            return String.format("[%s] Status: %s at Hub ID: %s", 
                timestamp.format(FORMATTER), status, hubId);
        }
    }
    static class DeliveryAttempt {
        private final LocalDateTime timestamp;
        private final String outcome;
        private final String notes;
        private final ProofOfDelivery proofOfDelivery; 
        public DeliveryAttempt(String outcome, String notes, ProofOfDelivery pod) {
            this.timestamp = LocalDateTime.now();
            this.outcome = outcome;
            this.notes = notes;
            this.proofOfDelivery = pod;
        }
        public boolean isSuccessful() {
            return "Successful".equalsIgnoreCase(outcome);
        }
        public String getOutcome() { return outcome; }
        @Override
        public String toString() {
            String result = String.format("[%s] Attempt Outcome: %s. Notes: %s", 
                timestamp.format(FORMATTER), outcome, notes);
            if (proofOfDelivery != null) {
                result += " (" + proofOfDelivery.toString() + ")";
            }
            return result;
        }
    }
    static class Customer {
        private final String customerId;
        private final String name;
        private final String address;
        public Customer(String name, String address) {
            this.customerId = UUID.randomUUID().toString().substring(0, 8);
            this.name = name;
            this.address = address;
        }
        public String getId() { return customerId; }
        public String getName() { return name; }
        @Override
        public String toString() {
            return String.format("Customer %s (ID: %s, Addr: %s)", name, customerId, address);
        }
    }
    static class Hub {
        private final String hubId;
        private final String name;
        private final String city;
        public Hub(String name, String city) {
            this.hubId = UUID.randomUUID().toString().substring(0, 6);
            this.name = name;
            this.city = city;
        }
        public String getId() { return hubId; }
        public String getName() { return name; }
        @Override
        public String toString() {
            return String.format("Hub %s (%s) [ID: %s]", name, city, hubId);
        }
    }
    static class Parcel {
        private final String parcelId;
        private final String customerId; 
        private final String description;
        private String status;
        private String currentLocation;
        private final List<ScanEvent> scanEvents;
        private final List<DeliveryAttempt> deliveryAttempts;
        public Parcel(String customerId, String description) {
            this.parcelId = UUID.randomUUID().toString().substring(0, 10);
            this.customerId = customerId;
            this.description = description;
            this.status = "CREATED";
            this.currentLocation = "N/A";
            this.scanEvents = new ArrayList<>();
            this.deliveryAttempts = new ArrayList<>();
        }
        public String getId() { return parcelId; }
        public String getStatus() { return status; }
        public void addScan(ScanEvent event) {
            this.scanEvents.add(event);
            this.status = event.getStatus();
            this.currentLocation = event.getHubId();
        }
        public void addDeliveryAttempt(DeliveryAttempt attempt) {
            this.deliveryAttempts.add(attempt);

            if (attempt.isSuccessful()) {
                this.status = "DELIVERED";
                this.currentLocation = "FINAL";
            } else if ("OUT_FOR_DELIVERY".equals(this.status)) {
                this.status = "ATTEMPT_FAILED_PENDING_REDELIVERY";
            }
            if (!attempt.isSuccessful() && deliveryAttempts.size() >= 3 && !"RETURNED".equals(this.status)) {
                System.out.println("ALERT: Parcel " + parcelId + " failed 3 attempts. Status set to RETURNED.");
                this.status = "RETURNED";
            }
        }
        public boolean isComplete() {
            return "DELIVERED".equals(status) || "RETURNED".equals(status);
        }
        public String getStatusTimeline() {
            StringBuilder timeline = new StringBuilder();
            for (ScanEvent event : scanEvents) {
                timeline.append(event).append("\n");
            }
            for (DeliveryAttempt attempt : deliveryAttempts) {
                timeline.append(attempt).append("\n");
            }
            return timeline.length() > 0 ? timeline.toString() : "No scans or attempts yet.";
        }
        @Override
        public String toString() {
            return String.format("Parcel %s (Desc: %s) - Status: %s, Last Loc: %s", 
                parcelId, description, status, currentLocation);
        }
    }
    static class Shipment {
        private final String shipmentId;
        private final String originHubId;
        private final String destinationCustomerId;
        private final List<Parcel> parcels;
        private String status;
        public Shipment(String originHubId, String destinationCustomerId) {
            this.shipmentId = UUID.randomUUID().toString().substring(0, 7);
            this.originHubId = originHubId;
            this.destinationCustomerId = destinationCustomerId;
            this.parcels = new ArrayList<>();
            this.status = "OPEN";
        }
        public String getId() { return shipmentId; }
        public void addParcel(Parcel parcel) { this.parcels.add(parcel); }
        public boolean canBeClosed() {
            if (parcels.isEmpty()) {
                return false;
            }
            boolean allComplete = true;
            for (Parcel parcel : parcels) {
                if (!parcel.isComplete()) {
                    allComplete = false;
                    break;
                }
            }
            if (allComplete && "OPEN".equals(status)) {
                this.status = "CLOSED";
            }
            return allComplete;
        }
        public String getSummary(Map<String, Hub> hubs, Map<String, Customer> customers) {
            StringBuilder summary = new StringBuilder();
            String originName = hubs.getOrDefault(originHubId, new Hub("Unknown", "")).getName();
            String destName = customers.getOrDefault(destinationCustomerId, new Customer("Unknown", "")).getName();
            summary.append("\n--- Shipment ").append(shipmentId).append(" (Status: ").append(status).append(") ---\n");
            summary.append("Origin: ").append(originName).append(", Destination: ").append(destName).append("\n");
            summary.append("Parcels:\n");
            for (Parcel parcel : parcels) {
                summary.append("  - ").append(parcel).append("\n");
            } 
            summary.append("All parcels complete? ").append(canBeClosed() ? "Yes" : "No").append("\n");
            return summary.toString();
        }
    }
    private final Map<String, Hub> hubs = new HashMap<>();
    private final Map<String, Customer> customers = new HashMap<>();
    private final Map<String, Parcel> parcels = new HashMap<>();
    private final Map<String, Shipment> shipments = new HashMap<>();
    private final Scanner scanner = new Scanner(System.in);
    public LogisticsApp() {
        String hubId1 = createHub("Main Depot", "Coimbatore");
        String hubId2 = createHub("Sorting Center", "Chennai");
        String customerId1 = createCustomer("Sakthi Murugan", "T.Nagar, Adaiyar");
        String customerId2 = createCustomer("Thirumalai", "RS Puram Main road, ukkadam");
        System.out.println("\nSystem initialized with two default hubs and customers.");
    }
    private String createHub(String name, String city) {
        Hub newHub = new Hub(name, city);
        hubs.put(newHub.getId(), newHub);
        return newHub.getId();
    }
    private String createCustomer(String name, String address) {
        Customer newCustomer = new Customer(name, address);
        customers.put(newCustomer.getId(), newCustomer);
        return newCustomer.getId();
    } 
    private <T> String displayAndGetChoice(Map<String, T> collection, String itemType) {
        if (collection.isEmpty()) {
            System.out.println("ERROR: No " + itemType + " available.");
            return null;
        }
        System.out.println("Select a " + itemType + ":");
        List<String> keys = new ArrayList<>(collection.keySet());
        for (int i = 0; i < keys.size(); i++) {
            System.out.printf("  %d. %s\n", i + 1, collection.get(keys.get(i)));
        }
        while (true) {
            try {
                System.out.print("Enter choice number: ");
                int choice = Integer.parseInt(scanner.nextLine());
                if (choice >= 1 && choice <= keys.size()) {
                    return keys.get(choice - 1);
                } else {
                    System.out.println("Invalid choice. Please select a valid number.");
                }
            } catch (NumberFormatException e) {
                System.out.println("Invalid input. Please enter a number.");
            }
        }
    }
    public void createNewParcel() {
        System.out.println("\n--- Create Parcel ---");
        String customerId = displayAndGetChoice(customers, "Customer");
        if (customerId == null) return;
        System.out.print("Enter parcel description (e.g., 'Small Box'): ");
        String description = scanner.nextLine();
        Parcel newParcel = new Parcel(customerId, description);
        parcels.put(newParcel.getId(), newParcel);
        System.out.println("Success: " + newParcel);
    }
    public void createNewShipment() {
        System.out.println("\n--- Create Shipment ---");
        if (hubs.isEmpty() || customers.isEmpty()) {
            System.out.println("ERROR: Need at least one Hub and one Customer.");
            return;
        }
        String originHubId = displayAndGetChoice(hubs, "Origin Hub");
        if (originHubId == null) return;
        String destinationCustomerId = displayAndGetChoice(customers, "Destination Customer");
        if (destinationCustomerId == null) return;
        Shipment newShipment = new Shipment(originHubId, destinationCustomerId);
        shipments.put(newShipment.getId(), newShipment);
        System.out.printf("Success: Created Shipment %s from Hub %s to Customer %s.\n", 
            newShipment.getId(), hubs.get(originHubId).getName(), customers.get(destinationCustomerId).getName());
        while (true) {
            System.out.print("Do you want to create and add a Parcel now? (y/n): ");
            if (!scanner.nextLine().trim().equalsIgnoreCase("y")) break;
            String customerId = destinationCustomerId;
            System.out.print("Enter parcel description: ");
            String description = scanner.nextLine();
            Parcel newParcel = new Parcel(customerId, description);
            parcels.put(newParcel.getId(), newParcel);
            newShipment.addParcel(newParcel);
            System.out.println("Added Parcel " + newParcel.getId() + " to Shipment " + newShipment.getId());
        }
    }
    public void addHub() {
        System.out.println("\n--- Add Hub ---");
        System.out.print("Enter Hub Name: ");
        String name = scanner.nextLine();
        System.out.print("Enter Hub City: ");
        String city = scanner.nextLine();
        Hub newHub = new Hub(name, city);
        hubs.put(newHub.getId(), newHub);
        System.out.println("Success: " + newHub);
    }
    public void recordScan() {
        System.out.println("\n--- Record Scan ---");
        String parcelId = displayAndGetChoice(parcels, "Parcel");
        if (parcelId == null) return;
        Parcel parcel = parcels.get(parcelId);
        if (parcel.isComplete()) {
            System.out.println("Cannot scan a DELIVERED or RETURNED parcel.");
            return;
        }
        String hubId = displayAndGetChoice(hubs, "Hub Location");
        if (hubId == null) return;
        System.out.println("Select Scan Status:");
        System.out.println("  1. RECEIVED_AT_HUB\n  2. IN_TRANSIT\n  3. OUT_FOR_DELIVERY");
        System.out.print("Enter choice (1-3): ");
        String choice = scanner.nextLine();
        String status;
        switch (choice) {
            case "1": status = "RECEIVED_AT_HUB"; break;
            case "2": status = "IN_TRANSIT"; break;
            case "3": status = "OUT_FOR_DELIVERY"; break;
            default: status = "IN_TRANSIT";
        }
        ScanEvent scan = new ScanEvent(hubId, status);
        parcel.addScan(scan);
        System.out.printf("Success: Parcel %s scanned. New Status: %s, Location: Hub %s.\n", 
            parcelId, parcel.getStatus(), hubId);
    }
    public void recordDeliveryAttempt() {
        System.out.println("\n--- Record Delivery Attempt ---");
        Map<String, Parcel> deliverableParcels = new HashMap<>();
        for (Map.Entry<String, Parcel> entry : parcels.entrySet()) {
            String status = entry.getValue().getStatus();
            if ("OUT_FOR_DELIVERY".equals(status) || "ATTEMPT_FAILED_PENDING_REDELIVERY".equals(status)) {
                deliverableParcels.put(entry.getKey(), entry.getValue());
            }
        }
        if (deliverableParcels.isEmpty()) {
            System.out.println("No parcels currently 'OUT_FOR_DELIVERY' or pending redelivery.");
            return;
        }
        String parcelId = displayAndGetChoice(deliverableParcels, "Parcel for Delivery Attempt");
        if (parcelId == null) return;
        Parcel parcel = parcels.get(parcelId);
        System.out.println("Enter Outcome:");
        System.out.println("  1. Successful\n  2. Customer Absent\n  3. Refused\n  4. Other Failure");
        System.out.print("Enter choice (1-4): ");
        String outcomeChoice = scanner.nextLine();
        String outcome;
        switch (outcomeChoice) {
            case "1": outcome = "Successful"; break;
            case "2": outcome = "Customer Absent"; break;
            case "3": outcome = "Refused"; break;
            case "4": 
            default: outcome = "Delivery Failure"; break;
        }
        System.out.print("Enter any delivery notes: ");
        String notes = scanner.nextLine();
        ProofOfDelivery pod = null;
        if (outcome.equals("Successful")) {
            // Business Rule 3: Proof of delivery required on success
            System.out.print("Enter PoD Type (Signature/Code): ");
            String podType = scanner.nextLine();
            System.out.print("Enter " + podType + " value: ");
            String podValue = scanner.nextLine();
            pod = new ProofOfDelivery(podType, podValue);
        }
        DeliveryAttempt attempt = new DeliveryAttempt(outcome, notes, pod);
        parcel.addDeliveryAttempt(attempt);
        System.out.printf("Success: Attempt recorded for Parcel %s. New Status: %s\n", parcelId, parcel.getStatus());
    }
    public void showParcelStatus() {
        System.out.println("\n--- Show Parcel Status ---");
        String parcelId = displayAndGetChoice(parcels, "Parcel");
        if (parcelId == null) return;
        Parcel parcel = parcels.get(parcelId);
        System.out.println("\n" + parcel);
        System.out.println("\n--- Status Timeline ---");
        System.out.println(parcel.getStatusTimeline());
        System.out.println("-----------------------");
        if (parcel.isComplete()) {
            System.out.printf("Parcel is complete: %s Notice: %s\n", 
                "DELIVERED".equals(parcel.getStatus()) ? "Delivery Confirmation" : "Return Notice", 
                "DELIVERED".equals(parcel.getStatus()) ? "Successfully delivered." : "Returned to Sender.");
        }
    }
    public void showShipmentSummary() {
        System.out.println("\n--- Shipment Summary ---");
        String shipmentId = displayAndGetChoice(shipments, "Shipment");
        if (shipmentId == null) return;
        Shipment shipment = shipments.get(shipmentId);
        System.out.println(shipment.getSummary(hubs, customers));
    }
    public static void main(String[] args) {
        LogisticsApp app = new LogisticsApp();
        while (true) {
            System.out.println("\n==================================");
            System.out.println(" LOGISTICS & PARCEL TRACKING SYSTEM ");
            System.out.println("==================================");
            System.out.println("1. Create Parcel");
            System.out.println("2. Create Shipment");
            System.out.println("3. Add Hub");
            System.out.println("4. Record Scan (Location/Status Update)");
            System.out.println("5. Record Delivery Attempt");
            System.out.println("6. Show Parcel Status Timeline");
            System.out.println("7. Show Shipment Summary (Check Closure Status)");
            System.out.println("8. Exit");
            System.out.print("Enter your choice: ");
            String choice = app.scanner.nextLine();
            try {
                switch (choice) {
                    case "1": app.createNewParcel(); break;
                    case "2": app.createNewShipment(); break;
                    case "3": app.addHub(); break;
                    case "4": app.recordScan(); break;
                    case "5": app.recordDeliveryAttempt(); break;
                    case "6": app.showParcelStatus(); break;
                    case "7": app.showShipmentSummary(); break;
                    case "8": 
                        System.out.println("Exiting application. Goodbye!");
                        return;
                    default:
                        System.out.println("Invalid choice. Please enter a number from 1 to 8.");
                }
            } catch (Exception e) {
                System.out.println("\n!!! An unexpected error occurred: " + e.getMessage());
            }
        }
    }
}

