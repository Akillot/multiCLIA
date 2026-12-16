package core.external;

public interface AppUi {

    boolean allow(AppManifest manifest, String from, boolean changed);

    void started(AppManifest manifest);

    void openPage(ExternalApp app, AppManifest manifest);
}
