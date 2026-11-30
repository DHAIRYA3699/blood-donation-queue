package bloodqueue.service;

/** Raised when an action is attempted on a donor in the wrong status (e.g. token for a deferred donor). */
public class InvalidStateException extends DonorException {
    public InvalidStateException(String m) { super(m); }
}
