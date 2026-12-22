package ru.funeralagency.android;

import android.app.Application;

import ru.funeralagency.android.net.AgencyNetwork;
import ru.funeralagency.android.security.RefreshVault;
import ru.funeralagency.android.security.Session;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AgencyApp extends Application {
    public AgencyNetwork network;
    public final ExecutorService io = Executors.newFixedThreadPool(4);

    @Override
    public void onCreate() {
        super.onCreate();
        network = new AgencyNetwork(BuildConfig.API_URL, new Session(new RefreshVault(this)));
    }
}
