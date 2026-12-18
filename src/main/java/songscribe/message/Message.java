package songscribe.message;

public abstract class Message {

    @Override
    public String toString() {
        return getClass().getSimpleName();
    }
}
