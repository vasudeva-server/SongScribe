package songscribe.message;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import net.engio.mbassy.bus.SyncMessageBus;
import net.engio.mbassy.bus.common.PublicationEvent;
import net.engio.mbassy.bus.error.IPublicationErrorHandler;
import net.engio.mbassy.bus.error.PublicationError;
import net.engio.mbassy.listener.Handler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.error.RuntimeError;
import songscribe.util.LogUtils;

/**
 * A message bus. A listener joins it for good through {@link #addProcessListener}, or for a
 * bounded time through a {@link MessageSubscription}. A {@code @Handler} that throws is fatal:
 * it has left the application in an undefined state.
 */
public final class MessageCenter {

    private static final Logger LOG = LoggerFactory.getLogger(MessageCenter.class);

    private final SyncMessageBus<Message> bus;

    /** The bus holds subscribers weakly, so this keeps a process listener reachable. */
    private final Queue<Object> processListeners = new ConcurrentLinkedQueue<>();

    public MessageCenter() {
        this(MessageCenter::exitOnPublicationError);
    }

    MessageCenter(IPublicationErrorHandler errorHandler) {
        bus = new SyncMessageBus<>(errorHandler);
        bus.subscribe(this);
    }

    /**
     * Handlers run in {@link HandlerPriority} order.
     * <p>
     * Delivery is synchronous and on the calling thread, so a handler observes — and may
     * change — the state the caller was in when it posted, and a post from inside a handler
     * completes before the outer post resumes.
     *
     * @effects before returning, runs every subscriber's handler whose parameter type is the
     *     message's type or a supertype of it
     */
    public void post(Message message) {
        if (LogUtils.isTracingMessages(LOG)) {
            LOG.debug("{}", message);
        }

        bus.post(message).now();
    }

    /**
     * The registration cannot be ended, so pass only a listener that must receive messages for
     * as long as this bus lives.
     *
     * @effects the listener begins receiving messages
     * @effects the listener stays reachable and registered for the life of this bus, though
     *          nothing else holds it
     */
    public void addProcessListener(Object listener) {
        processListeners.add(listener);
        bus.subscribe(listener);
    }

    void subscribe(Object listener) {
        bus.subscribe(listener);
    }

    void unsubscribe(Object listener) {
        bus.unsubscribe(listener);
    }

    // Do not narrow the parameter to DeadMessage. When every subscriber to a message was
    // unsubscribed or collected, MBassador publishes a FilteredMessage instead
    // (MessagePublication.execute), and wraps that in a DeadMessage if nothing handles it.
    @Handler
    private void onUndeliveredMessage(PublicationEvent event) {
        LOG.warn("No handler received {}", event.getMessage());
    }

    private static void exitOnPublicationError(PublicationError error) {
        var listener = error.getListener();
        var handler  = error.getHandler();
        var message  = error.getPublishedMessage();

        var detail = "Unhandled exception in @Handler\n" +
            "  listener: " + (listener != null ? listener.getClass().getName() : "<null>") + '\n' +
            "  handler:  " + (handler  != null ? handler.getName()             : "<null>") + '\n' +
            "  message:  " + (message  != null ? message.getClass().getSimpleName()  : "<null>");

        // MBassador swallows whatever a publication-error handler throws
        // (AbstractPubSubSupport.handlePublicationError catches Throwable). That is harmless in
        // the application, because RuntimeError.exit throws there only while an earlier fatal
        // error is already ending the process.
        throw RuntimeError.exit(detail, error.getCause());
    }
}
