package com.pulselink.devices;

import com.pulselink.domain.MonitoringRepository;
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
public final class DevicesViewModel_Factory implements Factory<DevicesViewModel> {
  private final Provider<MonitoringRepository> repositoryProvider;

  private DevicesViewModel_Factory(Provider<MonitoringRepository> repositoryProvider) {
    this.repositoryProvider = repositoryProvider;
  }

  @Override
  public DevicesViewModel get() {
    return newInstance(repositoryProvider.get());
  }

  public static DevicesViewModel_Factory create(Provider<MonitoringRepository> repositoryProvider) {
    return new DevicesViewModel_Factory(repositoryProvider);
  }

  public static DevicesViewModel newInstance(MonitoringRepository repository) {
    return new DevicesViewModel(repository);
  }
}
