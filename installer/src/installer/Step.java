package installer;

/**
 * Un passo dell'installazione. Gli step vengono caricati via ServiceLoader
 * (META-INF/services/installer.Step) ed eseguiti nell'ordine dato da order():
 * per aggiungere un nuovo passo basta una nuova classe che implementa Step e
 * una riga nel file services, senza modificare l'installer (OCP).
 */
public interface Step {

    /** Nome leggibile del passo (usato nei log). */
    String name();

    /** Priorità: ordini menores vengono eseguiti prima. */
    default int order() {
        return 100;
    }

    /** Esegue il passo. */
    void execute(InstallContext context) throws Exception;
}
