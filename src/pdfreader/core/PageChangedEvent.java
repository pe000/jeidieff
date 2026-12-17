package pdfreader.core;

/** Pubblicato quando cambia la pagina corrente. */
public record PageChangedEvent(int pageIndex, int pageCount) implements AppEvent {
}
