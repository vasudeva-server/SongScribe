package songscribe.message;

/**
 * The order in which the bus calls the {@code @Handler} methods for one message: higher runs
 * first. The order among handlers of equal priority is not defined, so two handlers that must
 * run in a fixed order name different levels.
 */
public final class HandlerPriority {

    /** The priority of a {@code @Handler} that names none. */
    public static final int LOW = 0;

    public static final int BELOW_LOW = LOW - 1;

    public static final int MEDIUM = LOW + 1;

    public static final int HIGH = MEDIUM + 1;

    public static final int ABOVE_HIGH = HIGH + 1;

    private HandlerPriority() {}
}
