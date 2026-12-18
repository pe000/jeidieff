package pdfreader.core;

import java.util.List;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.JMenu;

/**
 * Contratto di una funzionalità dell'applicazione (plugin).
 *
 * Una feature vive nel pannello laterale (una "card" con il suo toggle) e può
 * opzionalmente contribuire azioni alla toolbar, menu alla menu bar e comandi
 * con shortcut configurabili (modificabili dalle impostazioni).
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

    /**
     * Se true (default) la feature ha una card nel pannello laterale con toggle.
     * Se false è solo "headless" nel pannello: niente card, niente toggle
     * (es. feature che vive solo nel menu bar, come le impostazioni).
     */
    default boolean hasSideCard() {
        return true;
    }

    /**
     * Crea il componente Swing mostrato nella card del pannello laterale.
     * Viene chiamato (lazy) solo se hasSideCard() è true; può restituire null
     * altrimenti.
     */
    default JComponent createComponent(AppContext context) {
        return null;
    }

    /** Azioni extra aggiunte alla toolbar del frame, nell'ordine della lista. */
    default List<Action> toolbarActions() {
        return List.of();
    }

    /** Menu extra aggiunti alla menu bar del frame. */
    default List<JMenu> menus() {
        return List.of();
    }

    /**
     * Comandi con shortcut: vengono registrati nel CommandRegistry, quindi
     * compaiono nella barra dei menu/toolbar e sono modificabili dalle
     * impostazioni (sezione Comandi).
     */
    default List<Command> commands() {
        return List.of();
    }

    /** Chiamato quando la feature viene registrata (prima di menus/toolbar). */
    default void onRegister(AppContext context) {
    }

    /** Riceve tutti gli eventi pubblicati sul bus (iscrizione ad AppEvent). */
    default void onEvent(AppEvent event) {
    }
}
