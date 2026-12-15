package core.ui.pages;

import core.external.AppManifest;
import core.external.AppUi;
import core.external.ExternalApp;

import java.nio.file.Path;
import java.util.Locale;

import static core.ui.configs.AppearanceConfigs.*;
import static core.ui.configs.DisplayManager.readLine;
import static core.ui.configs.TextConfigs.*;
import static java.lang.System.out;

public final class ExternalAppUi implements AppUi {

    @Override
    public boolean allow(AppManifest manifest, Path appDir, boolean changed) {
        insertControlChars('n', 1);
        line(changed
                ? "Files of the app " + highlight(manifest.id()) + " have changed since you allowed it."
                : "App " + highlight(manifest.id()) + " wants to run for the first time.");
        line("Name:    " + manifest.name() + " " + manifest.version());
        line("Folder:  " + appDir);
        line("Command: " + String.join(" ", manifest.command()));
        line("It will run with your permissions and can read and change your files.");
        out.print(alignment(getDefaultTextAlignment()) + getColor(getLayoutColor()) + "Allow? [y/N]: ");

        String answer = readLine().trim().toLowerCase(Locale.ROOT);
        return answer.equals("y") || answer.equals("yes");
    }

    @Override
    public void started(AppManifest manifest) {
        insertControlChars('n', 1);
        line(title(manifest));
    }

    @Override
    public void openPage(ExternalApp app, AppManifest manifest) {
        AppPage.open(app, () -> title(manifest));
    }

    private static String title(AppManifest manifest) {
        return highlight(manifest.name() + " " + manifest.version())
                + (manifest.description().isEmpty() ? "" : " - " + manifest.description());
    }

    private static String highlight(String text) {
        return getColor(getMainColor()) + text + getColor(getLayoutColor());
    }

    private static void line(String text) {
        message(text, getLayoutColor(), getDefaultTextAlignment(), 0, out::print);
    }
}
