package bloodqueue.service;

/** Base class for all business-rule failures. */
public class DonorException extends RuntimeException {
    public DonorException(String m) { super(m); }
}
