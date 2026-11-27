package com.pulselink.settings;

import com.pulselink.domain.DebugStorageControls;
import com.pulselink.domain.MonitoringRepository;
import com.pulselink.domain.SettingsRepository;
import com.pulselink.domain.SimulatorControls;
import com.pulselink.domain.SyncDebugControls;
import com.pulselink.domain.SyncScheduler;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;

@ScopeMetadata
@QualifierMetadata
@DaggerGenerated
@Generated(
    value = "dagger.internal.codegen.ComponentProcessor",
    comments = "https://dagger.dev"
)
@SuppressWarnings({
    "unchecked",
    "rawtypes",
    "KotlinInternal",
    "KotlinInternalInJava",
    "cast",
    "deprecation",
    "nullness:initialization.field.uninitialized"
})
public final class SettingsViewModel_Factory implements Factory<SettingsViewModel> {
  private final Provider<SettingsRepository> preferencesProvider;

  private final Provider<MonitoringRepository> monitoringProvider;

  private final Provider<SimulatorControls> simulatorProvider;

  private final Provider<DebugStorageControls> storageDebugProvider;

  private final Provider<SyncScheduler> schedulerProvider;

  private final Provider<SyncDebugControls> syncDebugProvider;

  private SettingsViewModel_Factory(Provider<SettingsRepository> preferencesProvider,
      Provider<MonitoringRepository> monitoringProvider,
      Provider<SimulatorControls> simulatorProvider,
      Provider<DebugStorageControls> storageDebugProvider,
      Provider<SyncScheduler> schedulerProvider, Provider<SyncDebugControls> syncDebugProvider) {
    this.preferencesProvider = preferencesProvider;
    this.monitoringProvider = monitoringProvider;
    this.simulatorProvider = simulatorProvider;
    this.storageDebugProvider = storageDebugProvider;
    this.schedulerProvider = schedulerProvider;
    this.syncDebugProvider = syncDebugProvider;
  }

  @Override
  public SettingsViewModel get() {
    return newInstance(preferencesProvider.get(), monitoringProvider.get(), simulatorProvider.get(), storageDebugProvider.get(), schedulerProvider.get(), syncDebugProvider.get());
  }

  public static SettingsViewModel_Factory create(Provider<SettingsRepository> preferencesProvider,
      Provider<MonitoringRepository> monitoringProvider,
      Provider<SimulatorControls> simulatorProvider,
      Provider<DebugStorageControls> storageDebugProvider,
      Provider<SyncScheduler> schedulerProvider, Provider<SyncDebugControls> syncDebugProvider) {
    return new SettingsViewModel_Factory(preferencesProvider, monitoringProvider, simulatorProvider, storageDebugProvider, schedulerProvider, syncDebugProvider);
  }

  public static SettingsViewModel newInstance(SettingsRepository preferences,
      MonitoringRepository monitoring, SimulatorControls simulator,
      DebugStorageControls storageDebug, SyncScheduler scheduler, SyncDebugControls syncDebug) {
    return new SettingsViewModel(preferences, monitoring, simulator, storageDebug, scheduler, syncDebug);
  }
}
