package bloodqueue.store;

import bloodqueue.model.*;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;

/** JDBC store (SQLite by default). Multi-step changes run inside a transaction via inTransaction(). */
public class JdbcStore implements Store, AutoCloseable {
    private final Connection con;

    public JdbcStore(String url) throws SQLException {
        con = DriverManager.getConnection(url);
        try (Statement st = con.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS donors (donor_id TEXT PRIMARY KEY, name TEXT NOT NULL,"
                    + " blood_group TEXT NOT NULL, age INTEGER, last_donation TEXT, registered_on TEXT NOT NULL,"
                    + " status TEXT NOT NULL, reason TEXT, eligible_again TEXT, token_date TEXT,"
                    + " token_no INTEGER NOT NULL DEFAULT 0, donation_date TEXT)");
        }
    }
    @Override public void close() throws SQLException { con.close(); }

    private static RuntimeException wrap(SQLException e) { return new IllegalStateException("Database error: " + e.getMessage(), e); }
    private static String str(LocalDate d) { return d == null ? null : d.toString(); }
    private static LocalDate date(String s) { return s == null ? null : LocalDate.parse(s); }

    /** Runs the action as one atomic unit: commit on success, rollback on any failure. */
    public void inTransaction(Runnable action) {
        try {
            con.setAutoCommit(false);
            try { action.run(); con.commit(); }
            catch (RuntimeException e) { con.rollback(); throw e; }
            finally { con.setAutoCommit(true); }
        } catch (SQLException e) { throw wrap(e); }
    }

    @Override public void addDonor(Donor d) {
        try (PreparedStatement ps = con.prepareStatement(
                "INSERT INTO donors(donor_id,name,blood_group,age,last_donation,registered_on,status,reason,eligible_again,token_date,token_no,donation_date)"
                        + " VALUES(?,?,?,?,?,?,?,?,?,?,?,?)")) {
            ps.setString(1, d.getId()); ps.setString(2, d.getName()); ps.setString(3, d.getBloodGroup().name());
            if (d.getAge() == null) ps.setNull(4, Types.INTEGER); else ps.setInt(4, d.getAge());
            ps.setString(5, str(d.getLastDonation())); ps.setString(6, str(d.getRegisteredOn()));
            ps.setString(7, d.getStatus().name()); ps.setString(8, d.getReason());
            ps.setString(9, str(d.getEligibleAgain())); ps.setString(10, str(d.getTokenDate()));
            ps.setInt(11, d.getTokenNo()); ps.setString(12, str(d.getDonationDate()));
            ps.executeUpdate();
        } catch (SQLException e) { throw wrap(e); }
    }

    @Override public void updateDonor(Donor d) {
        try (PreparedStatement ps = con.prepareStatement(
                "UPDATE donors SET status=?, reason=?, eligible_again=?, token_date=?, token_no=?, donation_date=?, last_donation=? WHERE donor_id=?")) {
            ps.setString(1, d.getStatus().name()); ps.setString(2, d.getReason());
            ps.setString(3, str(d.getEligibleAgain())); ps.setString(4, str(d.getTokenDate()));
            ps.setInt(5, d.getTokenNo()); ps.setString(6, str(d.getDonationDate()));
            ps.setString(7, str(d.getLastDonation())); ps.setString(8, d.getId());
            ps.executeUpdate();
        } catch (SQLException e) { throw wrap(e); }
    }

    private Donor read(ResultSet rs) throws SQLException {
        int age = rs.getInt("age");
        Integer ageObj = rs.wasNull() ? null : age;
        Donor d = new Donor(rs.getString("donor_id"), rs.getString("name"), BloodGroup.valueOf(rs.getString("blood_group")),
                ageObj, date(rs.getString("last_donation")), date(rs.getString("registered_on")));
        d.setStatus(Status.valueOf(rs.getString("status")));
        d.setReason(rs.getString("reason"));
        d.setEligibleAgain(date(rs.getString("eligible_again")));
        d.setToken(date(rs.getString("token_date")), rs.getInt("token_no"));
        d.setDonationDate(date(rs.getString("donation_date")));
        return d;
    }

    @Override public Optional<Donor> findDonor(String id) {
        try (PreparedStatement ps = con.prepareStatement("SELECT * FROM donors WHERE donor_id=?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Optional.of(read(rs)) : Optional.empty(); }
        } catch (SQLException e) { throw wrap(e); }
    }

    @Override public List<Donor> donors() {
        List<Donor> list = new ArrayList<>();
        try (Statement st = con.createStatement(); ResultSet rs = st.executeQuery("SELECT * FROM donors ORDER BY registered_on, donor_id")) {
            while (rs.next()) list.add(read(rs));
        } catch (SQLException e) { throw wrap(e); }
        return list;
    }
}
