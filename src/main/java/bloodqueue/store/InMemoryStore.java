package bloodqueue.store;

import bloodqueue.model.Donor;
import java.util.*;

public class InMemoryStore implements Store {
    private final Map<String, Donor> donors = new LinkedHashMap<>();
    public void addDonor(Donor d) { donors.put(d.getId(), d); }
    public void updateDonor(Donor d) { donors.put(d.getId(), d); }
    public Optional<Donor> findDonor(String id) { return Optional.ofNullable(donors.get(id)); }
    public List<Donor> donors() { return new ArrayList<>(donors.values()); }
}
