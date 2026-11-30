package bloodqueue.model;

public enum BloodGroup {
    A_POS("A+"), A_NEG("A-"), B_POS("B+"), B_NEG("B-"), AB_POS("AB+"), AB_NEG("AB-"),
    O_POS("O+"), O_NEG("O-"), UNKNOWN("Unknown");

    private final String label;
    BloodGroup(String label) { this.label = label; }
    @Override public String toString() { return label; }

    /** Accepts "A+", "a+", "A_POS", "ab-", "unknown". */
    public static BloodGroup parse(String s) {
        String t = s.trim().toUpperCase().replace(' ', '_');
        for (BloodGroup g : values())
            if (g.label.equalsIgnoreCase(t) || g.name().equals(t)) return g;
        throw new IllegalArgumentException("Unknown blood group '" + s + "'. Use A+, A-, B+, B-, AB+, AB-, O+, O- or Unknown.");
    }
}
