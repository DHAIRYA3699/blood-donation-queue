package bloodqueue.model;

import java.time.LocalDate;

public class Donor {
    private final String id, name;
    private final BloodGroup bloodGroup;
    private final Integer age;              // null = not provided
    private final LocalDate lastDonation;   // null = first-time donor / not provided
    private final LocalDate registeredOn;
    private Status status;
    private String reason = "";
    private LocalDate eligibleAgain;
    private LocalDate tokenDate;
    private int tokenNo;                    // 0 = no token yet
    private LocalDate donationDate;

    public Donor(String id, String name, BloodGroup bloodGroup, Integer age, LocalDate lastDonation, LocalDate registeredOn) {
        this.id = id; this.name = name; this.bloodGroup = bloodGroup; this.age = age;
        this.lastDonation = lastDonation; this.registeredOn = registeredOn;
    }
    public String getId() { return id; }
    public String getName() { return name; }
    public BloodGroup getBloodGroup() { return bloodGroup; }
    public Integer getAge() { return age; }
    public LocalDate getLastDonation() { return lastDonation; }
    public LocalDate getRegisteredOn() { return registeredOn; }
    public Status getStatus() { return status; }
    public void setStatus(Status s) { this.status = s; }
    public String getReason() { return reason; }
    public void setReason(String r) { this.reason = r == null ? "" : r; }
    public LocalDate getEligibleAgain() { return eligibleAgain; }
    public void setEligibleAgain(LocalDate d) { this.eligibleAgain = d; }
    public LocalDate getTokenDate() { return tokenDate; }
    public int getTokenNo() { return tokenNo; }
    public void setToken(LocalDate date, int no) { this.tokenDate = date; this.tokenNo = no; }
    public LocalDate getDonationDate() { return donationDate; }
    public void setDonationDate(LocalDate d) { this.donationDate = d; }

    @Override public String toString() {
        return String.format("%s | %s | %s | age %s | last donation %s | %s%s%s",
                id, name, bloodGroup, age == null ? "n/a" : age, lastDonation == null ? "none" : lastDonation, status,
                tokenNo > 0 ? " | token T" + String.format("%03d", tokenNo) + " (" + tokenDate + ")" : "",
                reason.isEmpty() ? "" : " | " + reason);
    }
}
