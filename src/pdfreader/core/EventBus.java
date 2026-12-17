package pdfreader.core;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Bus di eventi minimale e type-safe: le feature si iscrivono a un tipo di
 * evento e pubblicano eventi senza dipendere da chi le consuma (DIP).
 */
public class EventBus {

    public interface Listener<T extends AppEvent> {
        void handle(T event);
    }

    private final Map<Class<?>, List<Listener<?>>> listeners = new ConcurrentHashMap<>();

    public <T extends AppEvent> void subscribe(Class<T> type, Listener<T> listener) {
        listeners.computeIfAbsent(type, k -> new CopyOnWriteArrayList<>()).add(listener);
    }

    @SuppressWarnings("unchecked")
    public <T extends AppEvent> void publish(T event) {
        fire(event.getClass(), event);
        // chi si iscrive ad AppEvent riceve tutti gli eventi
        if (event.getClass() != AppEvent.class) {
            fire(AppEvent.class, event);
        }
    }

    @SuppressWarnings("unchecked")
    private <T extends AppEvent> void fire(Class<?> type, T event) {
        List<Listener<?>> list = listeners.get(type);
        if (list != null) {
            for (Listener<?> l : list) {
                try {
                    ((Listener<T>) l).handle(event);
                } catch (Throwable t) {
                    // un listener che crasha non deve fermare gli altri né l'EDT
                    System.err.println("Errore in un listener per " + type.getSimpleName() + ": " + t);
                }
            }
        }
    }
}
