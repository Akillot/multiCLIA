package core.external;

import java.nio.file.Path;

public interface AppUi {

    boolean allow(AppManifest manifest, Path appDir, boolean changed);

    void started(AppManifest manifest);

    void openPage(ExternalApp app, AppManifest manifest);
}
