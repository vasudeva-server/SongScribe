package songscribe.message;

/**
 * The base of everything {@link MessageCenter#post} delivers. A message is immutable, because
 * every handler of one post reads the same instance.
 */
public abstract class Message {

    @Override
    public String toString() {
        return getClass().getSimpleName();
    }
}
