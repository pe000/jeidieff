package pdfreader.core;

import java.util.ArrayList;
import java.util.List;
import java.util.ServiceLoader;

/**
 * Registro delle feature: le carica automaticamente tramite ServiceLoader
 * (da META-INF/services/pdfreader.core.Feature) oppure programmaticamente
 * con register(). Ogni feature viene iscritta al bus degli eventi.
 */
public class FeatureRegistry {

    private final AppContext context;
    private final List<Feature> features = new ArrayList<>();

    public FeatureRegistry(AppContext context) {
        this.context = context;
    }

    /** Carica tutte le feature dichiarate in META-INF/services/pdfreader.core.Feature. */
    public void loadDefaults() {
        ServiceLoader.load(Feature.class).forEach(this::register);
    }

    /** Registra una feature esplicitamente (utile per test o plugin dinamici). */
    public void register(Feature feature) {
        features.add(feature);
        feature.onRegister(context);
        context.getEventBus().subscribe(AppEvent.class, feature::onEvent);
    }

    public List<Feature> getFeatures() {
        return List.copyOf(features);
    }
}
