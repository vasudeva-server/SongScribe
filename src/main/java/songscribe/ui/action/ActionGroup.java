package songscribe.ui.action;

import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.List;
import javax.swing.Action;

/**
 * A set of actions of which at most one is selected at a time.
 *
 * <h2>Lifecycle</h2>
 * Every group is a public constant of {@code Actions} and lives for the process, as do the
 * actions it listens to, so nothing ends the registrations.
 */
public class ActionGroup<T extends SelectableUIAction> implements PropertyChangeListener {

    private final List<T> actions;

    /**
     * @param actions at most one of them checked
     */
    @SafeVarargs
    public ActionGroup(T... actions) {
        this.actions = List.of(actions);
        this.actions.forEach(action -> action.addPropertyChangeListener(this));
    }

    public List<T> getActions() {
        return actions;
    }

    /**
     * @param source as for {@link UIAction#perform}
     */
    public void checkAndPerformIfUnchecked(T action, Object source) {
        var changed = !action.isSelected();
        action.setSelected(true);

        if (changed) {
            action.perform(source);
        }
    }

    @Override
    @SuppressWarnings("ObjectEquality")
    public void propertyChange(PropertyChangeEvent evt) {
        if (!Action.SELECTED_KEY.equals(evt.getPropertyName()) || !Boolean.TRUE.equals(evt.getNewValue())) {
            return;
        }

        for (var action : actions) {
            if (action != evt.getSource()) {
                action.setSelected(false);
            }
        }
    }
}
