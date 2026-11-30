package bloodqueue;

import bloodqueue.model.*;
import bloodqueue.service.*;
import bloodqueue.store.*;

import java.time.*;
import java.util.*;

/** Console UI. Usage: java -jar blood-donation-queue-1.0.jar [db-file | --memory] */
public class Main {
    private static final Scanner in = new Scanner(System.in);

    public static void main(String[] args) throws Exception {
        Store store;
        if (args.length > 0 && args[0].equals("--memory")) {
            store = new InMemoryStore();
            System.out.println("(running with temporary in-memory data)");
        } else {
            store = new JdbcStore("jdbc:sqlite:" + (args.length > 0 ? args[0] : "blood_donation.db"));
        }
        DonorService svc = new DonorService(store);
        System.out.println("=== Blood Donation Eligibility Queue ===");
        System.out.println("NOTE: eligibility here is an administrative pre-check only. It does not replace medical screening.");
        while (true) {
            System.out.println("\n1 Register donor        2 Resolve review        3 Issue token\n"
                    + "4 Call next in queue    5 Complete donation     6 Defer at screening\n"
                    + "7 Show waiting queue    8 Reports               9 Show donor\n"
                    + "0 Exit");
            String c = ask("Choose");
            if (c.equals("0")) break;
            try {
                switch (c) {
                    case "1" -> register(svc);
                    case "2" -> {
                        String id = ask("Donor ID");
                        boolean ok = ask("Approve for screening? (y/n)").equalsIgnoreCase("y");
                        System.out.println(svc.resolveReview(id, ok, ask("Note")));
                    }
                    case "3" -> System.out.println("Token issued: " + svc.issueToken(ask("Donor ID")));
                    case "4" -> System.out.println("Now calling: " + svc.callNext());
                    case "5" -> System.out.println(svc.completeDonation(ask("Donor ID")));
                    case "6" -> System.out.println(svc.deferAtScreening(ask("Donor ID"), ask("Reason")));
                    case "7" -> { List<Donor> w = svc.waitingList(); if (w.isEmpty()) System.out.println("Queue is empty."); w.forEach(System.out::println); }
                    case "8" -> reports(svc);
                    case "9" -> System.out.println(svc.get(ask("Donor ID")));
                    default -> System.out.println("Unknown option.");
                }
            } catch (DonorException | IllegalArgumentException | DateTimeException e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
        if (store instanceof JdbcStore js) js.close();
    }

    private static void register(DonorService svc) {
        String id = ask("Donor ID"), name = ask("Name");
        BloodGroup g = BloodGroup.parse(ask("Blood group (A+, O-, ... or Unknown)"));
        String a = ask("Age (blank if not provided)");
        Integer age;
        try { age = a.isBlank() ? null : Integer.valueOf(a); }
        catch (NumberFormatException e) { throw new IllegalArgumentException("Age must be a whole number."); }
        String l = ask("Last donation date yyyy-mm-dd (blank = first time)");
        Donor d = svc.register(id, name, g, age, l.isBlank() ? null : LocalDate.parse(l));
        System.out.println("Registered: " + d);
        if (d.getEligibleAgain() != null) System.out.println("Eligible again from: " + d.getEligibleAgain());
    }

    private static void reports(DonorService svc) {
        System.out.println("\n-- Today's screening list --");
        List<Donor> daily = svc.dailyScreeningList(LocalDate.now());
        if (daily.isEmpty()) System.out.println("None.");
        daily.forEach(System.out::println);

        System.out.println("\n-- Donors by blood group --");
        svc.donorGroupCounts().forEach((g, n) -> System.out.printf("%-8s %d%n", g, n));

        System.out.println("\n-- Deferred applications --");
        List<Donor> def = svc.deferredApplications();
        if (def.isEmpty()) System.out.println("None.");
        def.forEach(d -> System.out.println(d + (d.getEligibleAgain() != null ? " | eligible again " + d.getEligibleAgain() : "")));

        System.out.println("\n-- Awaiting review --");
        List<Donor> rev = svc.reviewQueue();
        if (rev.isEmpty()) System.out.println("None.");
        rev.forEach(System.out::println);

        System.out.println("\n-- Completed donations --");
        List<Donor> done = svc.completedDonations();
        if (done.isEmpty()) System.out.println("None.");
        done.forEach(d -> System.out.println(d.getDonationDate() + " | " + d.getId() + " | " + d.getName() + " | " + d.getBloodGroup()));
    }

    private static String ask(String label) { System.out.print(label + ": "); return in.hasNextLine() ? in.nextLine().trim() : "0"; }
}
