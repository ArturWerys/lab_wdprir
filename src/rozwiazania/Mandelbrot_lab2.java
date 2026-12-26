package rozwiazania;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntFunction;

// Laboratorium 2 – wielowątkowe generowanie zbioru Mandelbrota
public class Mandelbrot_lab2 {

    // Domyślne parametry zbioru Mandelbrota
    private static final double MIN_REAL = -2.1;
    private static final double MAX_REAL = 0.6;
    private static final double MIN_IMAG = -1.2;
    private static final double MAX_IMAG = 1.2;
    private static final int MAX_ITERATIONS = 200;

    // Liczba iteracji do przekroczenia |z| > 2 lub osiągnięcia limitu.
    public static int mandelbrotIterations(double cRel, double cImag, int maxIterations) {
        int iterations = 0;

        // Warunki początkowe
        double x = 0;
        double y = 0;

        double z_rel = 0;
        double z_im = 0;

        while (iterations < maxIterations) {
            iterations += 1;

            z_rel = Math.pow(x, 2) - Math.pow(y, 2) + cRel;
            z_im = 2 * x * y + cImag;

            if (Math.pow(z_rel, 2) + Math.pow(z_im, 2) <= 4) {
                x = z_rel;
                y = z_im;
            } else {
                break;
            }
        }

        return iterations;
    }

    // Wariant 1 – osobny wątek dla każdego poziomego pasa obrazu.
    public static BufferedImage generateImageThreads(
            int width, int height,
            double minReal, double maxReal,
            double minImag, double maxImag,
            int maxIterations,
            int numThreads) {

        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        int[] pixels = ((DataBufferInt) image.getRaster()
                .getDataBuffer()).getData();

        // Odległości między sąsiednimi pikselami na płaszczyźnie zespolonej.
        double stepReal = (maxReal - minReal) / (width - 1);
        double stepImag = (maxImag - minImag) / (height - 1);

        Thread[] workers = new Thread[numThreads];

        for (int i = 0; i < numThreads; i++) {
            int start = i * height / numThreads;
            int end = (i + 1) * height / numThreads;

            // Każdy pas obejmuje wiersze z przedziału [start, end).
            Thread thread = new Thread(() -> {
                for (int h = start; h < end; h++) {
                    for (int w = 0; w < width; w++) {
                        double cReal = minReal + w * stepReal;

                        // Im niższy wiersz obrazu, tym mniejsza część urojona.
                        double cImag = maxImag - h * stepImag;

                        int iterations = mandelbrotIterations(cReal, cImag, maxIterations);

                        double t = (double) iterations / maxIterations;
                        Color color;
                        if (iterations == maxIterations) {
                            color = Color.BLACK;
                        } else {
                            color = Color.getHSBColor(
                                    (float) (0.61 + 9 * t),
                                    0.55f,
                                    0.75f);
                        }

                        int index = h * width + w;
                        pixels[index] = color.getRGB();
                    }
                }
            });

            workers[i] = thread;
            thread.start();
        }

        for (Thread worker : workers) {
            try {
                worker.join();
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        }

        return image;
    }

    // Wariant 2 – nowa pula wątków dla każdego obrazu.
    public static BufferedImage generateImageThreadPool(
            int width, int height,
            double minReal, double maxReal,
            double minImag, double maxImag,
            int maxIterations,
            int numThreads) {

        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        int[] pixels = ((DataBufferInt) image.getRaster()
                .getDataBuffer()).getData();

        // Odległości między sąsiednimi pikselami na płaszczyźnie zespolonej.
        double stepReal = (maxReal - minReal) / (width - 1);
        double stepImag = (maxImag - minImag) / (height - 1);

        ExecutorService threadPool = Executors.newFixedThreadPool(numThreads);
        Future<?>[] tasks = new Future<?>[numThreads];

        for (int i = 0; i < numThreads; i++) {
            int start = i * height / numThreads;
            int end = (i + 1) * height / numThreads;

            // Każdy pas obejmuje wiersze z przedziału [start, end).
            tasks[i] = threadPool.submit(() -> {
                for (int h = start; h < end; h++) {
                    for (int w = 0; w < width; w++) {
                        double cReal = minReal + w * stepReal;

                        // Im niższy wiersz obrazu, tym mniejsza część urojona.
                        double cImag = maxImag - h * stepImag;

                        int iterations = mandelbrotIterations(cReal, cImag, maxIterations);

                        double t = (double) iterations / maxIterations;
                        Color color;
                        if (iterations == maxIterations) {
                            color = Color.BLACK;
                        } else {
                            color = Color.getHSBColor(
                                    (float) (0.61 + 9 * t),
                                    0.55f,
                                    0.75f);
                        }

                        int index = h * width + w;
                        pixels[index] = color.getRGB();
                    }
                }
            });
        }

        for (Future<?> task : tasks) {
            try {
                task.get();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException(e);
            } catch (ExecutionException e) {
                throw new RuntimeException(e);
            }
        }

        threadPool.shutdown();

        return image;
    }

    // Wariant 3 – wspólna pula wątków dla całej serii pomiarów.
    public static BufferedImage generateImageThreadPoolReused(
            int width, int height,
            double minReal, double maxReal,
            double minImag, double maxImag,
            int maxIterations,
            int numThreads,
            ExecutorService threadPool) {

        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        int[] pixels = ((DataBufferInt) image.getRaster()
                .getDataBuffer()).getData();

        // Odległości między sąsiednimi pikselami na płaszczyźnie zespolonej.
        double stepReal = (maxReal - minReal) / (width - 1);
        double stepImag = (maxImag - minImag) / (height - 1);

        Future<?>[] tasks = new Future<?>[numThreads];

        for (int i = 0; i < numThreads; i++) {
            int start = i * height / numThreads;
            int end = (i + 1) * height / numThreads;

            // Każdy pas obejmuje wiersze z przedziału [start, end).
            tasks[i] = threadPool.submit(() -> {
                for (int h = start; h < end; h++) {
                    for (int w = 0; w < width; w++) {
                        double cReal = minReal + w * stepReal;

                        // Im niższy wiersz obrazu, tym mniejsza część urojona.
                        double cImag = maxImag - h * stepImag;

                        int iterations = mandelbrotIterations(cReal, cImag, maxIterations);

                        double t = (double) iterations / maxIterations;
                        Color color;
                        if (iterations == maxIterations) {
                            color = Color.BLACK;
                        } else {
                            color = Color.getHSBColor(
                                    (float) (0.61 + 9 * t),
                                    0.55f,
                                    0.75f);
                        }

                        int index = h * width + w;
                        pixels[index] = color.getRGB();
                    }
                }
            });
        }

        for (Future<?> task : tasks) {
            try {
                task.get();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException(e);
            } catch (ExecutionException e) {
                throw new RuntimeException(e);
            }
        }

        return image;
    }

    // Podział na bloki po maksymalnie blockSize pikseli – do uzupełnienia.
    public static BufferedImage generateImageThreadPoolBlocks(
            int width, int height,
            double minReal, double maxReal,
            double minImag, double maxImag,
            int maxIterations,
            int blockSize,
            ExecutorService threadPool) {

        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        int[] pixels = ((DataBufferInt) image.getRaster()
                .getDataBuffer()).getData();

        int totalPixels = width * height;
        int jobs = (totalPixels + blockSize - 1) / blockSize;

        // Odległości między sąsiednimi pikselami na płaszczyźnie zespolonej.
        double stepReal = (maxReal - minReal) / (width - 1);
        double stepImag = (maxImag - minImag) / (height - 1);

        int batchSize = 4096;
        Future<?>[] tasks = new Future<?>[batchSize];


        for (int i = 0; i < jobs; i++) {

            int start = i * blockSize;
            int end = Math.min(totalPixels, (i + 1) * blockSize);

            tasks[i % batchSize] = threadPool.submit(() -> {

                for (int index = start; index < end; index++) {

                    int h = index / width;
                    int w = index % width;

                    // Obliczenia Mandelbrota
                    double cReal = minReal + w * stepReal;

                    // Im niższy wiersz obrazu, tym mniejsza część urojona.
                    double cImag = maxImag - h * stepImag;

                    int iterations = mandelbrotIterations(cReal, cImag, maxIterations);

                    double t = (double) iterations / maxIterations;
                    Color color;
                    if (iterations == maxIterations) {
                        color = Color.BLACK;
                    } else {
                        color = Color.getHSBColor(
                                (float) (0.61 + 9 * t),
                                0.55f,
                                0.75f);
                    }

                    pixels[index] = color.getRGB();
                }
            });

            // Sprawdzenie, czy zapełniliśmy partię
            // lub przekazaliśmy ostatnie zadanie
            if ((i + 1) % batchSize == 0 || i + 1 == jobs) {

                int currentBatchSize = (i + 1) % batchSize;

                if (currentBatchSize == 0) {
                    currentBatchSize = batchSize;
                }

                // Oczekiwanie na zakończenie aktualnej partii
                for (int j = 0; j < currentBatchSize; j++) {

                    try {
                        tasks[j].get();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(e);
                    } catch (ExecutionException e) {
                        throw new RuntimeException(e);
                    }
                }
            }
        }

        return image;
    }

    // Średni czas generowania jednego obrazu w sekundach.
    public static double measureAverageTime(
            int size, int repetitions,
            IntFunction<BufferedImage> generator) {
        long totalTime = 0;

        for (int i = 0; i < repetitions; i++) {
            long img_start_time = System.nanoTime();
            generator.apply(size);
            long img_end_time = System.nanoTime();

            long time_img = img_end_time - img_start_time;
            totalTime += time_img;
        }

        return (double) totalTime / repetitions / 1e9;
    }

    public static void main(String[] args) throws IOException {
        File wyniki = new File("src/rozwiazania/wyniki");
        wyniki.mkdirs();

        int[] sizes = {16, 32, 64, 128, 256, 512, 1024, 2048, 4096, 8192};

        int[] blockSizes = {4, 8, 16, 32, 64, 128};

        int repetitions = 20;

        int numThreads = Runtime.getRuntime().availableProcessors();

        System.out.println("Liczba wątków: " + numThreads);

        // Wariant 1 – zwykłe wątki
        /*
        String filename = "mandelbrot_threads.csv";
        System.out.println("Zwykłe wątki");
        IntFunction<BufferedImage> generator = size ->
                generateImageThreads (                        size, size,
                        MIN_REAL, MAX_REAL,
                        MIN_IMAG, MAX_IMAG,
                        MAX_ITERATIONS, numThreads);
        */

        // Wariant 2 – nowa pula przy każdym wywołaniu
        /*
        String filename = "mandelbrot_thread_pool.csv";
        System.out.println("Pula tworzona przy każdym generowaniu obrazu");
        IntFunction<BufferedImage> generator = size ->
                generateImageThreadPool(
                        size, size,
                        MIN_REAL, MAX_REAL,
                        MIN_IMAG, MAX_IMAG,
                        MAX_ITERATIONS, numThreads);
        */

        // Wariant 3 – pula tworzona jednorazowo
//        ExecutorService threadPool = Executors.newFixedThreadPool(numThreads);
//
//        String filename = "mandelbrot_thread_pool_reused.csv";
//        System.out.println("Pula tworzona jednorazowo");
//
//        IntFunction<BufferedImage> generator = size ->
//                Mandelbrot_lab2.generateImageThreadPoolReused(
//                        size, size,
//                        MIN_REAL, MAX_REAL,
//                        MIN_IMAG, MAX_IMAG,
//                        MAX_ITERATIONS, numThreads, threadPool);

        // Wariant 4 – badanie wpływu wielkości bloków

        ExecutorService threadPool = Executors.newFixedThreadPool(numThreads);

        String filename = "mandelbrot_blocks.csv";

        try (PrintWriter writer = new PrintWriter(new File(wyniki, filename))) {

            writer.println("size,pixels,block_size,average_time_s");

            for (int blockSize : blockSizes) {

                System.out.println("Rozmiar bloku: " + blockSize);

                IntFunction<BufferedImage> generator = size ->
                        generateImageThreadPoolBlocks(
                                size, size,
                                MIN_REAL, MAX_REAL,
                                MIN_IMAG, MAX_IMAG,
                                MAX_ITERATIONS, blockSize, threadPool);

                // Rozgrzewka JVM
                for (int i = 0; i < repetitions; i++) {
                    generator.apply(512);
                }

                // Pomiary oraz zapis wyników
                for (int size : sizes) {

                    long pixels = (long) size * size;

                    double averageTime = measureAverageTime(
                            size, repetitions, generator);

                    System.out.println(
                            size + " x " + size + ": "
                                    + averageTime + " s");

                    writer.println(size + "," + pixels + ","
                            + blockSize + "," + averageTime);

                    writer.flush();
                }
            }

        } finally {
            threadPool.shutdown();
        }
    }
}
