package core.external;

import java.nio.file.Path;

@FunctionalInterface
public interface Consent {
    boolean allow(AppManifest manifest, Path appDir, boolean changed);
}
