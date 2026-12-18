package songscribe.message;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.engio.mbassy.bus.MBassador;
import net.engio.mbassy.bus.error.PublicationError;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.error.RuntimeError;
import songscribe.util.LogUtils;

/**
 * The application's message bus. A listener joins and leaves it only through
 * {@link MessageSubscription}. A {@code @Handler} that throws is fatal: it has left the
 * application in an undefined state.
 */
public final class MessageCenter {

    private static final Logger LOG = LoggerFactory.getLogger(MessageCenter.class);

    /**
     * The bus holds subscribers weakly, so a process listener stays reachable through
     * {@link #processListeners}, which is replaced with the bus so that a retired bus releases
     * its listeners.
     */
    private record Installed(MBassador<Message> bus, Set<Object> processListeners) {

        Installed(MBassador<Message> bus) {
            this(bus, ConcurrentHashMap.newKeySet());
        }
    }

    private static volatile Installed installed =
        new Installed(new MBassador<>(MessageCenter::exitOnPublicationError));

    private MessageCenter() {}

    /** Subscriptions and process listeners on the bus this replaces are not carried over. */
    static void setBus(MBassador<Message> bus) {
        installed = new Installed(bus);
    }

    /**
     * Handlers run in {@link HandlerPriority} order.
     * <p>
     * Delivery is synchronous and on the calling thread, so a handler observes — and may
     * change — the state the caller was in when it posted, and a post from inside a handler
     * completes before the outer post resumes.
     *
     * @effects runs every matching subscriber's handler before returning
     */
    public static void post(Message message) {
        if (LogUtils.isTracingMessages(LOG)) {
            LOG.debug("{}", message);
        }

        installed.bus().post(message).now();
    }

    /**
     * Package-private because {@link MessageSubscription} is the only caller: it ties every
     * registration to the lifetime that ends it. The bus holds subscribers weakly.
     */
    static void subscribe(Object listener) {
        installed.bus().subscribe(listener);
    }

    static void subscribeForProcess(Object listener) {
        var current = installed;
        current.processListeners().add(listener);
        current.bus().subscribe(listener);
    }

    static void unsubscribe(Object listener) {
        installed.bus().unsubscribe(listener);
    }

    static String describe(PublicationError error) {
        return whichHandlerThrew(error) + "\n  cause:    " + error.getCause();
    }

    private static String whichHandlerThrew(PublicationError error) {
        var listener = error.getListener();
        var handler  = error.getHandler();
        var message  = error.getPublishedMessage();

        return "Unhandled exception in @Handler\n" +
            "  listener: " + (listener != null ? listener.getClass().getName() : "<null>") + '\n' +
            "  handler:  " + (handler  != null ? handler.getName()             : "<null>") + '\n' +
            "  message:  " + (message  != null ? message.getClass().getSimpleName()  : "<null>");
    }

    /**
     * MBassador swallows what a publication-error handler throws, so the process exits inside
     * {@link RuntimeError#exit}, before the {@code throw} is reached.
     */
    static void exitOnPublicationError(PublicationError error) {
        throw RuntimeError.exit(whichHandlerThrew(error), error.getCause());
    }
}
