package thunder.hack.features.modules;

import net.fabricmc.loader.api.FabricLoader;
import thunder.hack.ThunderHack;
import thunder.hack.setting.Setting;

import java.lang.reflect.Method;

/** Delegate to the installed Meteor instance without loading its classes on standalone clients. */
public abstract class MeteorModule extends Module {
    private static final boolean installed = FabricLoader.getInstance().isModLoaded("meteor-client");
    public final Setting<Boolean> meteor = new Setting<>("Meteor", false, v -> installed);
    private final String meteorName;
    private Object delegate;
    private Method toggle, active;
    private boolean owned, failed, nativeStarted;

    protected MeteorModule(String name, Category category, String meteorName) {
        super(name, category);
        this.meteorName = meteorName;
    }

    @Override public java.util.List<Setting<?>> getSettings() {
        var settings = super.getSettings();
        settings.remove(meteor);
        settings.addFirst(meteor);
        return settings;
    }

    public final boolean usesMeteor() {
        return installed && meteor.getValue() && !failed;
    }

    public final boolean nativeEnabled() {
        return isEnabled() && !usesMeteor();
    }

    protected boolean pauseMeteor() { return false; }
    protected void startNative() {}
    protected void stopNative() {}
    protected void tickNative() {}

    private void connect() throws ReflectiveOperationException {
        Class<?> modules = Class.forName("meteordevelopment.meteorclient.systems.modules.Modules");
        Object registry = modules.getMethod("get").invoke(null);
        if (registry == null) return;
        Object target = modules.getMethod("get", String.class).invoke(registry, meteorName);
        if (target == null) throw new NoSuchFieldException(meteorName);
        active = target.getClass().getMethod("isActive");
        toggle = target.getClass().getMethod("toggle");
        delegate = target;
    }

    private void release() {
        try {
            // A module already running before we attached belongs to the user.
            if (owned && (boolean) active.invoke(delegate)) toggle.invoke(delegate);
        } catch (ReflectiveOperationException | RuntimeException e) {
            ThunderHack.LOGGER.warn("Could not release Meteor " + meteorName, e);
        } finally {
            owned = false;
            delegate = null;
        }
    }

    private void sync() {
        if (usesMeteor()) {
            if (nativeStarted) {
                stopNative();
                nativeStarted = false;
            }
            if (pauseMeteor()) {
                release();
                return;
            }
            try {
                if (delegate == null) {
                    connect();
                    if (delegate != null && !(boolean) active.invoke(delegate)) {
                        toggle.invoke(delegate);
                        owned = (boolean) active.invoke(delegate);
                    }
                }
                // Respect Meteor's own keybind and automatic shutdown.
                if (delegate != null && !(boolean) active.invoke(delegate)) disable();
                return;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                release();
                failed = true;
                ThunderHack.LOGGER.warn("Meteor integration unavailable for " + meteorName, e);
            }
        }
        if (delegate != null) release();
        if (!nativeStarted) {
            nativeStarted = true;
            startNative();
        }
    }

    @Override public final void onEnable() {
        failed = false;
        sync();
    }

    @Override public final void onUpdate() {
        sync();
        if (nativeEnabled()) tickNative();
    }

    @Override public final void onDisable() {
        release();
        if (nativeStarted && !fullNullCheck()) stopNative();
        nativeStarted = false;
    }

    @Override public void onLogout() {
        release();
        nativeStarted = false;
    }

    @Override public void onUnload() {
        if (!isEnabled()) onDisable();
    }

    @Override public String getDisplayInfo() {
        return usesMeteor() ? "Meteor" : null;
    }
}
