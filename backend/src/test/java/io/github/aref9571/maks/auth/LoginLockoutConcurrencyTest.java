package io.github.aref9571.maks.auth;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.aref9571.maks.TestcontainersConfiguration;
import io.github.aref9571.maks.common.error.ApiException;
import io.github.aref9571.maks.user.UserRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class LoginLockoutConcurrencyTest {

    private static final int PARALLEL_FAILURES = 4;

    @Autowired private AuthService authService;

    @Autowired private UserRepository userRepository;

    @Test
    void parallelWrongPasswordsAreAllCounted() throws Exception {
        String email = "race-" + UUID.randomUUID() + "@example.com";
        authService.register(new RegisterRequest(email, "Race Test", "correct horse battery"));
        CountDownLatch startSignal = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(PARALLEL_FAILURES);
        List<Future<?>> attempts = new ArrayList<>();
        for (int i = 0; i < PARALLEL_FAILURES; i++) {
            attempts.add(
                    executor.submit(() -> {
                        startSignal.await();
                        try {
                            authService.login(new LoginRequest(email, "wrong password here"));
                        } catch (ApiException expected) {
                            return null;
                        }
                        return null;
                    }));
        }

        startSignal.countDown();
        for (Future<?> attempt : attempts) {
            attempt.get(30, TimeUnit.SECONDS);
        }
        executor.shutdown();

        int counted = userRepository.findByEmail(email).orElseThrow().failedLoginAttempts();
        assertThat(counted).isEqualTo(PARALLEL_FAILURES);
    }
}
