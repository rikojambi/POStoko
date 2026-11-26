package com.umkm.smartpos;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.app.SceneRouter;
import com.umkm.smartpos.business.admin.PendingRestore;
import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.util.AppPaths;
import javafx.application.Application;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;

/** Entry point aplikasi desktop UMKM SmartPOS. */
public final class SmartPosApplication extends Application {

    private static final Logger log = LoggerFactory.getLogger(SmartPosApplication.class);

    private AppContext context;
    private SceneRouter router;

    @Override
    public void init() {
        try {
            AppPaths.ensureDirectories();
            System.setProperty("smartpos.log.dir", AppPaths.logDirectory().toString());
        } catch (Exception e) {
            throw new IllegalStateException("Gagal menyiapkan direktori data aplikasi", e);
        }
    }

    @Override
    public void start(Stage stage) {
        Optional<String> restoreMessage = PendingRestore.apply(
                AppPaths.backupDirectory(), AppPaths.databaseFile());
        DatabaseManager database = new DatabaseManager(AppPaths.databaseFile());
        context = new AppContext(database);
        restoreMessage.ifPresent(message -> {
            context.backups().recordStartupRestore(message);
            log.info(message);
        });
        router = new SceneRouter(stage, context);
        router.showLogin();
        log.info("UMKM SmartPOS siap. Database: {}", database.databasePath());
    }

    @Override
    public void stop() {
        if (router != null) {
            router.shutdown();
        }
        if (context != null && !context.database().isClosed()) {
            context.database().close();
        }
        log.info("UMKM SmartPOS ditutup.");
    }

    public static void main(String[] args) {
        launch(args);
    }
}
