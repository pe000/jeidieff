package pdfreader.core;

import java.util.List;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.KeyStroke;

/**
 * Contratto di una funzionalità dell'applicazione (plugin).
 *
 * Una feature vive nel pannello laterale (una "card" con il suo toggle) e può
 * opzionalmente contribuire azioni alla toolbar e scorciatoie da tastiera.
 * Riceve gli eventi del bus tramite onEvent.
 *
 * Per aggiungere una nuova funzionalità basta creare una classe che implementa
 * questa interfaccia e registrarla in META-INF/services/pdfreader.core.Feature:
 * nessuna modifica al nucleo è richiesta (OCP).
 */
public interface Feature {

    /** Identificativo univoco della card (es. "pages"). */
    String id();

    /** Etichetta del toggle nel pannello laterale (es. "Pagine"). */
    String title();

    /** Crea il componente Swing mostrato nella card del pannello laterale. */
    JComponent createComponent(AppContext context);

    /** Azioni extra aggiunte alla toolbar del frame, nell'ordine della lista. */
    default List<Action> toolbarActions() {
        return List.of();
    }

    /** Scorciatoie da tastiera registrate sul frame. */
    default List<KeyBinding> keyBindings() {
        return List.of();
    }

    /** Chiamato quando la feature viene registrata. */
    default void onRegister(AppContext context) {
    }

    /** Riceve tutti gli eventi pubblicati sul bus (iscrizione ad AppEvent). */
    default void onEvent(AppEvent event) {
    }

    /** Scorciatoia da tastiera: tasto + nome + azione. */
    record KeyBinding(KeyStroke keyStroke, String name, Action action) {
    }
}
