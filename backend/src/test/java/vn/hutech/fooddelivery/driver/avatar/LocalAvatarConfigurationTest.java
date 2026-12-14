package vn.hutech.fooddelivery.driver.avatar;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class LocalAvatarConfigurationTest {
    @TempDir Path customRoot;

    private ApplicationContextRunner standardConfiguration() throws Exception {
        var source = new YamlPropertySourceLoader()
            .load("main-application-yaml", new ClassPathResource("application.yml")).getFirst();
        return new ApplicationContextRunner()
            .withInitializer(context -> {
                var properties = context.getEnvironment().getPropertySources();
                // Test the actual shipped YAML with controlled environment inputs,
                // independently of a developer's private .env/system configuration.
                properties.remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
                properties.remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);
                properties.addLast(source);
            })
            .withUserConfiguration(LocalAvatarStorage.class);
    }

    @Test void standardLocalStartupHasPersistentStorageWithoutQaConfiguration() throws Exception {
        standardConfiguration().run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getEnvironment().getProperty("app.avatar.storage-root"))
                .isEqualTo("./storage/avatars");
            assertThat(ReflectionTestUtils.getField(context.getBean(LocalAvatarStorage.class), "root"))
                .isEqualTo(Path.of("./storage/avatars").toAbsolutePath().normalize());
        });
    }

    @Test void explicitStorageRootRetainsPrecedence() throws Exception {
        standardConfiguration().withPropertyValues("AVATAR_STORAGE_ROOT=" + customRoot)
            .run(context -> {
                assertThat(context).hasNotFailed();
                assertThat(ReflectionTestUtils.getField(context.getBean(LocalAvatarStorage.class), "root"))
                    .isEqualTo(customRoot.toAbsolutePath().normalize());
            });
    }
}
