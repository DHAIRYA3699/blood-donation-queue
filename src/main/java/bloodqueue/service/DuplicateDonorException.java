package bloodqueue.service;

public class DuplicateDonorException extends DonorException {
    public DuplicateDonorException(String id) { super("A donor with ID '" + id + "' is already registered."); }
}
