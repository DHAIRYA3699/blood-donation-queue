package bloodqueue.model;

public enum Status {
    ELIGIBLE_FOR_SCREENING("Eligible for Screening"), DEFERRED("Deferred"),
    REQUIRES_REVIEW("Requiring Review"), IN_QUEUE("In Queue"),
    CALLED("At Screening Counter"), DONATED("Donation Completed");

    private final String label;
    Status(String label) { this.label = label; }
    @Override public String toString() { return label; }
}
