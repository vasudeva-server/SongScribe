package songscribe.message;

/** The order in which the bus calls the {@code @Handler} methods for one message: higher runs first. */
public final class HandlerPriority {

    public static final int HIGH = 27;
    public static final int MEDIUM = 13;
    public static final int LOW = 0;

    private HandlerPriority() {}
}
