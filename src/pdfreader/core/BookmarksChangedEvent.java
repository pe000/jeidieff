package pdfreader.core;

/**
 * Pubblicato quando il modello dei segnalibri viene modificato.
 * dirty=true => ci sono modifiche non salvate nel file.
 */
public record BookmarksChangedEvent(boolean dirty) implements AppEvent {
}
