package com.yesilim.e2e.support;

import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Senaryo biter bitmez (geçse de kalsa da, tarayıcı kapanmadan önce) son durumu kaydeder ve tarayıcı kaydını
 * {@code target/e2e-kayitlar/<TestSınıfı>/<testMetodu>.gif} olarak yazar. CI bu klasörü artifact olarak saklar.
 */
public class RecordingOnFinish implements AfterTestExecutionCallback {

    static final Path RECORDINGS = Path.of("target", "e2e-kayitlar");

    @Override
    public void afterTestExecution(ExtensionContext context) {
        Object instance = context.getRequiredTestInstance();
        if (!(instance instanceof E2ETestBase test) || test.recorder == null) {
            return;
        }
        boolean passed = context.getExecutionException().isEmpty();
        test.recorder.captureFinal(passed);
        Path file = RECORDINGS.resolve(context.getRequiredTestClass().getSimpleName())
                .resolve(context.getRequiredTestMethod().getName() + (passed ? "" : "-BASARISIZ") + ".gif");
        try {
            GifWriter.write(test.recorder.frames(), file);
            System.out.println("[E2E] Tarayıcı kaydı: " + file + " (" + test.recorder.frames().size() + " adım)");
        } catch (IOException | RuntimeException e) {
            System.err.println("[E2E] Tarayıcı kaydı yazılamadı: " + e.getMessage());
        }
    }
}
