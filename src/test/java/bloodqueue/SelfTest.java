package bloodqueue;

import bloodqueue.model.*;
import bloodqueue.service.*;
import bloodqueue.store.*;

import java.time.*;
import java.util.*;

/** Dependency-free tests: java -cp target/classes:target/test-classes bloodqueue.SelfTest */
public class SelfTest {
    static int passed = 0;
    static void check(String n, boolean ok) { if (!ok) throw new AssertionError("FAILED: " + n); passed++; System.out.println("  ok  " + n); }
    static void throwsA(String n, Class<? extends Exception> type, Runnable r) {
        try { r.run(); } catch (Exception e) { check(n, type.isInstance(e)); return; }
        throw new AssertionError("FAILED (no exception): " + n);
    }

    public static void main(String[] a) {
        Clock clock = Clock.fixed(Instant.parse("2026-11-26T05:00:00Z"), ZoneId.of("UTC"));
        LocalDate today = LocalDate.of(2026, 11, 26);
        DonorService s = new DonorService(new InMemoryStore(), clock);

        Donor ok = s.register("d001", "Ravi", BloodGroup.parse("o+"), 30, today.minusDays(200));
        check("eligible donor", ok.getStatus() == Status.ELIGIBLE_FOR_SCREENING);
        check("id normalised", ok.getId().equals("D001"));
        check("first-time donor eligible", s.register("D002", "Neha", BloodGroup.A_NEG, 22, null).getStatus() == Status.ELIGIBLE_FOR_SCREENING);
        check("boundary: exactly 18 ok", s.register("D003", "Kid", BloodGroup.B_POS, 18, null).getStatus() == Status.ELIGIBLE_FOR_SCREENING);
        Donor young = s.register("D004", "Teen", BloodGroup.B_POS, 17, null);
        check("under 18 deferred", young.getStatus() == Status.DEFERRED);
        Donor recent = s.register("D005", "Sam", BloodGroup.AB_POS, 40, today.minusDays(30));
        check("recent donation deferred", recent.getStatus() == Status.DEFERRED);
        check("eligible-again date", recent.getEligibleAgain().equals(today.minusDays(30).plusDays(90)));
        check("exactly 90 days ok", s.register("D006", "Al", BloodGroup.O_NEG, 40, today.minusDays(90)).getStatus() == Status.ELIGIBLE_FOR_SCREENING);
        check("missing age -> review", s.register("D007", "NoAge", BloodGroup.A_POS, null, null).getStatus() == Status.REQUIRES_REVIEW);
        check("unknown group -> review", s.register("D008", "NoGrp", BloodGroup.UNKNOWN, 30, null).getStatus() == Status.REQUIRES_REVIEW);
        check("future date -> review", s.register("D009", "Fut", BloodGroup.A_POS, 30, today.plusDays(2)).getStatus() == Status.REQUIRES_REVIEW);
        check("over 65 -> review", s.register("D010", "Old", BloodGroup.A_POS, 70, null).getStatus() == Status.REQUIRES_REVIEW);

        throwsA("duplicate id", DuplicateDonorException.class, () -> s.register("d001", "X", BloodGroup.A_POS, 30, null));
        throwsA("bad id", InvalidDonorDataException.class, () -> s.register("!", "X", BloodGroup.A_POS, 30, null));
        throwsA("bad age", InvalidDonorDataException.class, () -> s.register("D099", "X", BloodGroup.A_POS, 200, null));
        throwsA("blank name", InvalidDonorDataException.class, () -> s.register("D098", " ", BloodGroup.A_POS, 30, null));
        throwsA("bad group text", IllegalArgumentException.class, () -> BloodGroup.parse("Z+"));

        throwsA("deferred cannot get token", InvalidStateException.class, () -> s.issueToken("D004"));
        throwsA("review cannot get token", InvalidStateException.class, () -> s.issueToken("D007"));
        s.resolveReview("D007", true, "Age verified from ID card");
        check("review approved", s.get("D007").getStatus() == Status.ELIGIBLE_FOR_SCREENING);
        throwsA("review needs note", InvalidDonorDataException.class, () -> s.resolveReview("D008", false, " "));
        s.resolveReview("D008", false, "Group could not be confirmed");
        check("review rejected -> deferred", s.get("D008").getStatus() == Status.DEFERRED);

        check("token 1", s.issueToken("D001").getTokenNo() == 1);
        check("token 2", s.issueToken("D002").getTokenNo() == 2);
        check("token 3", s.issueToken("D007").getTokenNo() == 3);
        throwsA("no double token", InvalidStateException.class, () -> s.issueToken("D001"));
        check("queue size", s.waitingList().size() == 3);

        // restart: queue rebuilt from the store in token order
        Store shared = new InMemoryStore();
        DonorService s1 = new DonorService(shared, clock);
        s1.register("ZZ1", "A", BloodGroup.A_POS, 30, null); s1.register("ZZ2", "B", BloodGroup.A_POS, 30, null);
        s1.issueToken("ZZ2"); s1.issueToken("ZZ1");
        check("queue survives restart in token order", new DonorService(shared, clock).callNext().getId().equals("ZZ2"));

        check("FIFO call order", s.callNext().getId().equals("D001"));
        throwsA("cannot complete if not called", InvalidStateException.class, () -> s.completeDonation("D002"));
        s.completeDonation("D001");
        check("donated", s.get("D001").getStatus() == Status.DONATED && s.get("D001").getDonationDate().equals(today));
        s.callNext();
        throwsA("defer needs reason", InvalidDonorDataException.class, () -> s.deferAtScreening("D002", ""));
        s.deferAtScreening("D002", "low haemoglobin");
        check("deferred at counter", s.get("D002").getStatus() == Status.DEFERRED);
        check("last in queue", s.callNext().getId().equals("D007"));
        throwsA("empty queue", InvalidStateException.class, s::callNext);

        check("daily list in token order", s.dailyScreeningList(today).stream().mapToInt(Donor::getTokenNo).boxed().toList().equals(List.of(1, 2, 3)));
        check("group counts", s.donorGroupCounts().get(BloodGroup.A_POS) == 3 && s.donorGroupCounts().get(BloodGroup.O_NEG) == 1);
        check("deferred report", s.deferredApplications().size() == 4);
        check("completed report", s.completedDonations().size() == 1);
        System.out.println("\nAll " + passed + " checks passed.");
    }
}
