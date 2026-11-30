package bloodqueue.service;

import bloodqueue.model.*;
import bloodqueue.service.ScreeningRules.Decision;
import bloodqueue.store.Store;

import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

public class DonorService {
    private final Store store;
    private final Clock clock;
    /** FIFO waiting queue of donor IDs; rebuilt from the store on start-up so it survives restarts. */
    private final Queue<String> waiting = new ArrayDeque<>();

    public DonorService(Store store) { this(store, Clock.systemDefaultZone()); }

    public DonorService(Store store, Clock clock) {
        this.store = store; this.clock = clock;
        store.donors().stream()
                .filter(d -> d.getStatus() == Status.IN_QUEUE)
                .sorted(Comparator.comparing(Donor::getTokenDate).thenComparingInt(Donor::getTokenNo))
                .forEach(d -> waiting.add(d.getId()));
    }

    private LocalDate today() { return LocalDate.now(clock); }

    public Donor get(String id) {
        return store.findDonor(norm(id)).orElseThrow(() -> new InvalidDonorDataException("No donor with ID '" + id + "'."));
    }
    private static String norm(String id) { return id == null ? "" : id.trim().toUpperCase(); }

    // ---------- 1 + 3. register and validate ----------
    public Donor register(String id, String name, BloodGroup group, Integer age, LocalDate lastDonation) {
        id = norm(id);
        if (!id.matches("[A-Z0-9-]{3,20}")) throw new InvalidDonorDataException("Donor ID must be 3-20 letters, digits or '-'.");
        if (name == null || name.isBlank()) throw new InvalidDonorDataException("Name is required.");
        if (group == null) throw new InvalidDonorDataException("Blood group is required (use Unknown if not known).");
        if (age != null && (age < 1 || age > 120)) throw new InvalidDonorDataException("Age must be between 1 and 120.");
        if (lastDonation != null && lastDonation.isBefore(LocalDate.of(1950, 1, 1)))
            throw new InvalidDonorDataException("Last donation date is not realistic.");
        if (store.findDonor(id).isPresent()) throw new DuplicateDonorException(id);

        Donor d = new Donor(id, name.trim(), group, age, lastDonation, today());
        Decision dec = ScreeningRules.evaluate(d, today());
        d.setStatus(dec.status());
        d.setReason(dec.reason());
        d.setEligibleAgain(dec.eligibleAgain());
        store.addDonor(d);
        return d;
    }

    /** Staff decision for a donor marked Requiring Review. */
    public Donor resolveReview(String id, boolean approve, String note) {
        Donor d = get(id);
        require(d, Status.REQUIRES_REVIEW, "resolve a review");
        if (note == null || note.isBlank()) throw new InvalidDonorDataException("A note is required to resolve a review.");
        d.setStatus(approve ? Status.ELIGIBLE_FOR_SCREENING : Status.DEFERRED);
        d.setReason((approve ? "Cleared by staff: " : "Rejected by staff: ") + note.trim());
        store.updateDonor(d);
        return d;
    }

    // ---------- 4. tokens and queue ----------
    public Donor issueToken(String id) {
        Donor d = get(id);
        require(d, Status.ELIGIBLE_FOR_SCREENING, "receive a token");
        LocalDate today = today();
        int next = store.donors().stream().filter(x -> today.equals(x.getTokenDate()))
                .mapToInt(Donor::getTokenNo).max().orElse(0) + 1;
        d.setToken(today, next);
        d.setStatus(Status.IN_QUEUE);
        store.updateDonor(d);
        waiting.add(d.getId());
        return d;
    }

    /** Calls the donor at the head of the queue to the screening counter. */
    public Donor callNext() {
        String id = waiting.poll();
        if (id == null) throw new InvalidStateException("The waiting queue is empty.");
        Donor d = get(id);
        d.setStatus(Status.CALLED);
        store.updateDonor(d);
        return d;
    }

    public List<Donor> waitingList() {
        return waiting.stream().map(this::get).collect(Collectors.toList());
    }

    /** Clinical staff found the donor unsuitable at the counter. */
    public Donor deferAtScreening(String id, String reason) {
        Donor d = get(id);
        require(d, Status.CALLED, "be deferred at screening");
        if (reason == null || reason.isBlank()) throw new InvalidDonorDataException("A deferral reason is required.");
        d.setStatus(Status.DEFERRED);
        d.setReason("Deferred at screening: " + reason.trim());
        store.updateDonor(d);
        return d;
    }

    public Donor completeDonation(String id) {
        Donor d = get(id);
        require(d, Status.CALLED, "complete a donation");
        d.setStatus(Status.DONATED);
        d.setDonationDate(today());
        d.setReason("");
        store.updateDonor(d);
        return d;
    }

    private static void require(Donor d, Status needed, String action) {
        if (d.getStatus() != needed)
            throw new InvalidStateException("Donor " + d.getId() + " is '" + d.getStatus() + "' and cannot " + action
                    + " (must be '" + needed + "').");
    }

    // ---------- 5. reports ----------
    /** Everyone who got a token on the given date, in token order. */
    public List<Donor> dailyScreeningList(LocalDate date) {
        return store.donors().stream().filter(d -> date.equals(d.getTokenDate()))
                .sorted(Comparator.comparingInt(Donor::getTokenNo)).collect(Collectors.toList());
    }

    /** Donor count per blood group (all groups listed, even if zero). */
    public Map<BloodGroup, Long> donorGroupCounts() {
        Map<BloodGroup, Long> m = store.donors().stream()
                .collect(Collectors.groupingBy(Donor::getBloodGroup, () -> new EnumMap<>(BloodGroup.class), Collectors.counting()));
        for (BloodGroup g : BloodGroup.values()) m.putIfAbsent(g, 0L);
        return m;
    }

    public List<Donor> deferredApplications() {
        return store.donors().stream().filter(d -> d.getStatus() == Status.DEFERRED)
                .sorted(Comparator.comparing(Donor::getRegisteredOn).thenComparing(Donor::getId)).collect(Collectors.toList());
    }

    public List<Donor> reviewQueue() {
        return store.donors().stream().filter(d -> d.getStatus() == Status.REQUIRES_REVIEW).collect(Collectors.toList());
    }

    public List<Donor> completedDonations() {
        return store.donors().stream().filter(d -> d.getStatus() == Status.DONATED)
                .sorted(Comparator.comparing(Donor::getDonationDate).thenComparing(Donor::getId)).collect(Collectors.toList());
    }

    public Map<Status, Long> statusCounts() {
        Map<Status, Long> m = store.donors().stream()
                .collect(Collectors.groupingBy(Donor::getStatus, () -> new EnumMap<>(Status.class), Collectors.counting()));
        for (Status s : Status.values()) m.putIfAbsent(s, 0L);
        return m;
    }
}
