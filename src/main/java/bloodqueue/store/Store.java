package bloodqueue.store;

import bloodqueue.model.Donor;
import java.util.List;
import java.util.Optional;

public interface Store {
    void addDonor(Donor d);
    void updateDonor(Donor d);
    Optional<Donor> findDonor(String id);
    List<Donor> donors();
}
