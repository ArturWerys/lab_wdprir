package rozwiazania;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.PrintWriter;
import java.awt.image.DataBufferInt;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntFunction;

// Drugie zadanie laboratoryjne - wątki

public class Mandelbrot_lab2 {

    // Domyślne parametry zbioru Mandelbrota
    private static final double MIN_REAL = -2.1;
    private static final double MAX_REAL = 0.6;
    private static final double MIN_IMAG = -1.2;
    private static final double MAX_IMAG = 1.2;
    private static final int MAX_ITERATIONS = 200;

    // Funkcja sprawdzająca po ilu iteracjach przekroczymy warunek |z| > 2
    public static int mandelbrotIterations(double cRel, double cImag, int maxIterations){

        int iterations = 0;

        // Warunki początkowe
        double x = 0;
        double y = 0;

        double z_rel = 0;
        double z_im = 0;

        while (iterations < maxIterations) {
            iterations += 1;

            z_rel = Math.pow(x,2) - Math.pow(y,2) + cRel;
            z_im = 2 * x * y + cImag;

            if (Math.pow(z_rel,2) + Math.pow(z_im,2) <= 4){
                x = z_rel;
                y = z_im;
            }
            else {
                break;
            }

        }
        return iterations;
    }

    // Funkcja do generacji obrazka
    public static BufferedImage generateImageThreads(
            int width, int height,
            double minReal, double maxReal,
            double minImag, double maxImag,
            int maxIterations,
            int numThreads) {

       BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        int[] pixels = ((DataBufferInt) image.getRaster()
                .getDataBuffer()).getData();

        // Korzystając z ciągu arytmetycznego obliczam odległości między kolejnymi pikselami
        // (dla liczb zespolonych, bo one nie idą taką numeracją jak piksele 0,1,2,...)

        double stepReal = (maxReal - minReal) / (width-1);
        double stepImag = (maxImag - minImag) / (height-1);

        // Podział pikseli pomiędzy n wątków, n na maksa szerokich 'pasów' pikseli

        Thread[] workers = new Thread[numThreads];

        for(int i=0; i < numThreads; i++){

            int start = i * height/numThreads;
            int end = (i+1) * height/numThreads;

            // Obliczanie przydzielonego pasa obrazu
            Thread thread = new Thread(() -> {

                for(int h = start; h <end; h++){

                    for(int w = 0; w < width; w++){

                        double cReal = minReal + w * stepReal;

                        // Y obrazu schodzą do coraz niższych wartości
                        double cImag = maxImag - h * stepImag;

                        int iterations = mandelbrotIterations(cReal, cImag, maxIterations);

                        double t = (double) iterations/maxIterations;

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

        for (Thread worker: workers){
            try {
                worker.join();
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        }
        return image;
    }

    public static BufferedImage generateImageThreadPool(
            int width, int height,
            double minReal, double maxReal,
            double minImag, double maxImag,
            int maxIterations,
            int numThreads) {

        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        int[] pixels = ((DataBufferInt) image.getRaster()
                .getDataBuffer()).getData();

        // Korzystając z ciągu arytmetycznego obliczam odległości między kolejnymi pikselami
        // (dla liczb zespolonych, bo one nie idą taką numeracją jak piksele 0,1,2,...)

        double stepReal = (maxReal - minReal) / (width-1);
        double stepImag = (maxImag - minImag) / (height-1);

        // Utworzenie puli wątków
        ExecutorService threadPool = Executors.newFixedThreadPool(numThreads);
        Future<?>[] tasks = new Future<?>[numThreads];

        for(int i=0; i < numThreads; i++){

            int start = i * height/numThreads;
            int end = (i+1) * height/numThreads;

            // Obliczanie przydzielonego pasa obrazu
            tasks[i] = threadPool.submit(() -> {

                for(int h = start; h <end; h++){

                    for(int w = 0; w < width; w++){

                        double cReal = minReal + w * stepReal;

                        // Y obrazu schodzą do coraz niższych wartości
                        double cImag = maxImag - h * stepImag;

                        int iterations = mandelbrotIterations(cReal, cImag, maxIterations);

                        double t = (double) iterations/maxIterations;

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

        // Korzystając z ciągu arytmetycznego obliczam odległości między kolejnymi pikselami
        // (dla liczb zespolonych, bo one nie idą taką numeracją jak piksele 0,1,2,...)

        double stepReal = (maxReal - minReal) / (width-1);
        double stepImag = (maxImag - minImag) / (height-1);

        // Utworzenie puli wątków

        Future<?>[] tasks = new Future<?>[numThreads];

        for(int i=0; i < numThreads; i++){

            int start = i * height/numThreads;
            int end = (i+1) * height/numThreads;

            // Obliczanie przydzielonego pasa obrazu
            tasks[i] = threadPool.submit(() -> {

                for(int h = start; h <end; h++){

                    for(int w = 0; w < width; w++){

                        double cReal = minReal + w * stepReal;

                        // Y obrazu schodzą do coraz niższych wartości
                        double cImag = maxImag - h * stepImag;

                        int iterations = mandelbrotIterations(cReal, cImag, maxIterations);

                        double t = (double) iterations/maxIterations;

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

    public static double measureAverageTime(int size, int repetitions, IntFunction<BufferedImage> generator){

        long totalTime = 0;

        for(int i=0; i < repetitions; i++){
            long img_start_time = System.nanoTime();
            generator.apply(size);
            long img_end_time = System.nanoTime();
            long time_img = img_end_time - img_start_time;
            totalTime += time_img;
        }

        return (double) totalTime / repetitions / 1e9;
    }

    public static void main(String[] args) throws IOException {

        int[] sizes = {16, 32, 64, 128, 256, 512,
                1024, 2048, 4096, 8192};

        int repetitions = 20;
        int numThreads = Runtime.getRuntime().availableProcessors();

        System.out.println("Liczba wątków: " + numThreads);

        // WARIANT 1 - zwykłe wątki


//        String filename = "mandelbrot_threads.csv";
//        System.out.println("Zwykłe wątki");
//        IntFunction<BufferedImage> generator = size ->
//                generateImageThreads(
//                        size, size,
//                        MIN_REAL, MAX_REAL,
//                        MIN_IMAG, MAX_IMAG,
//                        MAX_ITERATIONS, numThreads);


        // WARIANT 2 - nowa pula przy każdym wywołaniu

//        String filename = "mandelbrot_thread_pool.csv";
//        System.out.println("Pula tworzona przy każdym generowaniu obrazu");
//        IntFunction<BufferedImage> generator = size ->
//                generateImageThreadPool(
//                        size, size,
//                        MIN_REAL, MAX_REAL,
//                        MIN_IMAG, MAX_IMAG,
//                        MAX_ITERATIONS, numThreads);

        // WARIANT 3 - pula tworzona jednorazowo

        ExecutorService threadPool = Executors.newFixedThreadPool(numThreads);

        String filename = "mandelbrot_thread_pool_reused.csv";
        System.out.println("Pula tworzona jednorazowo");

        IntFunction<BufferedImage> generator = size ->
                generateImageThreadPoolReused(
                        size, size,
                        MIN_REAL, MAX_REAL,
                        MIN_IMAG, MAX_IMAG,
                        MAX_ITERATIONS, numThreads, threadPool);
        // Rozgrzewka JVM

        for (int i = 0; i < repetitions; i++) {
            generator.apply(512);
        }

        // Pomiary oraz zapis wyników

        try (PrintWriter writer = new PrintWriter(filename)) {

            writer.println("size,pixels,average_time_s");

            for (int size : sizes) {

                long pixels = (long) size * size;

                double averageTime = measureAverageTime(
                        size, repetitions, generator);

                System.out.println(
                        size + " x " + size + ": "
                                + averageTime + " s");

                writer.println(size + "," + pixels + "," + averageTime);
                writer.flush();
            }
        } threadPool.shutdown();
    }
}
