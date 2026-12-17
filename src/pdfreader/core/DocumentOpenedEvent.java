package pdfreader.core;

import java.io.File;

/** Pubblicato quando un documento PDF viene aperto. */
public record DocumentOpenedEvent(PdfDocumentModel model, File file) implements AppEvent {
}
