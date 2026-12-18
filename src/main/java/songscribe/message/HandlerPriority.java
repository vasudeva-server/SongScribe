package songscribe.message;

/**
 * The order in which the bus calls the {@code @Handler} methods for one message: higher runs
 * first. The order among handlers of equal priority is not defined, so two handlers that must
 * run in a fixed order name different levels.
 */
public final class HandlerPriority {

    /**
     * The priority of a {@code @Handler} that names none. This value must equal the default of
     * {@link net.engio.mbassy.listener.Handler#priority()}: if the two differ, every handler that
     * names no priority leaves this level, and a handler that relies on running at it, such as
     * {@code ActionReflector.musicSelectionDidChangeReflectSelection}, runs out of order.
     */
    public static final int LOW = 0;

    public static final int BELOW_LOW = LOW - 1;

    public static final int MEDIUM = LOW + 1;

    public static final int HIGH = MEDIUM + 1;

    public static final int ABOVE_HIGH = HIGH + 1;

    private HandlerPriority() {}
}
