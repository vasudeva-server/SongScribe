package songscribe.ui.action;

import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.List;
import javax.swing.Action;

import org.jspecify.annotations.Nullable;

/**
 * A set of actions of which at most one is selected at a time.
 *
 * <h2>Lifecycle</h2>
 * Every group is a public constant of {@code Actions} and lives for the process, as do the
 * actions it listens to, so nothing ends the registrations.
 */
public class ActionGroup<T extends SelectableUIAction> implements PropertyChangeListener {

    private final List<T> actions;

    @SafeVarargs
    public ActionGroup(T... actions) {
        this.actions = List.of(actions);
        this.actions.forEach(action -> action.addPropertyChangeListener(this));
    }

    public List<T> getActions() {
        return actions;
    }

    @Nullable
    public T getSelected() {
        return actions.stream().filter(SelectableUIAction::isSelected).findFirst().orElse(null);
    }

    public void clearSelection() {
        actions.forEach(action -> action.setSelected(false));
    }

    public boolean anySelected() {
        return actions.stream().anyMatch(SelectableUIAction::isSelected);
    }

    public void select(T action, Object source) {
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
