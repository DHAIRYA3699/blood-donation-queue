package bloodqueue.service;

import bloodqueue.model.*;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

/**
 * Predefined ADMINISTRATIVE screening rules only. They decide whether a donor may join the
 * screening queue; they never replace the medical screening done by clinical staff.
 */
public class ScreeningRules {
    public static final int MIN_AGE = 18;
    public static final int MAX_AGE = 65;
    public static final int MIN_INTERVAL_DAYS = 90;

    public record Decision(Status status, String reason, LocalDate eligibleAgain) {}

    @FunctionalInterface
    public interface Rule { Optional<Decision> check(Donor d, LocalDate today); }

    /** Rules are checked in order; the first one that fires decides. */
    public static final List<Rule> RULES = List.of(
        // 1. information must be usable
        (d, t) -> d.getAge() == null
            ? Optional.of(new Decision(Status.REQUIRES_REVIEW, "Age not provided", null)) : Optional.empty(),
        (d, t) -> d.getBloodGroup() == BloodGroup.UNKNOWN
            ? Optional.of(new Decision(Status.REQUIRES_REVIEW, "Blood group not provided", null)) : Optional.empty(),
        (d, t) -> d.getLastDonation() != null && d.getLastDonation().isAfter(t)
            ? Optional.of(new Decision(Status.REQUIRES_REVIEW, "Last donation date is in the future", null)) : Optional.empty(),
        // 2. hard administrative limits
        (d, t) -> d.getAge() < MIN_AGE
            ? Optional.of(new Decision(Status.DEFERRED, "Below minimum age of " + MIN_AGE, null)) : Optional.empty(),
        (d, t) -> {
            if (d.getLastDonation() == null) return Optional.empty();
            long days = ChronoUnit.DAYS.between(d.getLastDonation(), t);
            return days < MIN_INTERVAL_DAYS
                ? Optional.of(new Decision(Status.DEFERRED, "Donated " + days + " day(s) ago; minimum gap is " + MIN_INTERVAL_DAYS,
                        d.getLastDonation().plusDays(MIN_INTERVAL_DAYS)))
                : Optional.empty();
        },
        // 3. staff judgement
        (d, t) -> d.getAge() > MAX_AGE
            ? Optional.of(new Decision(Status.REQUIRES_REVIEW, "Above usual upper age of " + MAX_AGE + "; staff to confirm", null))
            : Optional.empty()
    );

    public static Decision evaluate(Donor d, LocalDate today) {
        return RULES.stream().map(r -> r.check(d, today)).flatMap(Optional::stream).findFirst()
                .orElse(new Decision(Status.ELIGIBLE_FOR_SCREENING, "", null));
    }
}
