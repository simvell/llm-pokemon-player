package com.simvel.pokemon;

import org.bytedeco.opencv.global.opencv_core;
import org.bytedeco.opencv.opencv_core.Mat;
import org.bytedeco.opencv.global.opencv_imgcodecs;
import org.bytedeco.opencv.global.opencv_imgproc;
import org.bytedeco.opencv.opencv_core.Point;
import org.jetbrains.annotations.Nullable;
import org.opencv.core.Scalar;

import java.util.Base64;

import static org.bytedeco.opencv.global.opencv_core.normalize;

public class ImageSimilarity {
    public static void main(String[] args)
    {
        // Paths to your images
        String imagePath1 = "iVBORw0KGgoAAAANSUhEUgAAAFUAAABVCAIAAAC3lz8NAAAA1UlEQVR4Xu3PoY0CABTA0D8IyHMXJBMgcKgzGCbAIVgEi2CPW4CwBAqNQzJAR2iTp+o6n9fHbJhU+kdS6R9JpX8klf6RVPpHUukfSaV/JJX+kVT6R1LpH0mlfySV/pFU+kdS6R9JpX8klf6RVPpHUukfSaV/JJX+kVT6R1LpH0mlfySV/pFU+kdS6R9JpX8klf6RVPpHUukfSaV/JJX+kVT6R1LpH0mlfySV/pFU+kdS0f+/n2+zefzfzeZ2uZrN+Xgym91mazY/i6XZrH9XZnP425t9AUIYTzPaK4xEAAAAAElFTkSuQmCC";
        String imagePath2 = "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";

        // Load images
        Double similarity = similarityBase64(imagePath1, imagePath2);
        if (similarity == null) return;
        System.out.println("Image similarity (histogram correlation): " + similarity);
    }

    @Nullable
    private static Double similarity(String imagePath1, String imagePath2)
    {
        Mat img1 = opencv_imgcodecs.imread(imagePath1);
        Mat img2 = opencv_imgcodecs.imread(imagePath2);

        if (img1.empty() || img2.empty())
        {
            System.err.println("Error: Could not load one or both images.");
            return null;
        }

        // Convert to grayscale
        Mat gray1 = new Mat();
        Mat gray2 = new Mat();
        opencv_imgproc.cvtColor(img1, gray1, opencv_imgproc.COLOR_BGR2GRAY);
        opencv_imgproc.cvtColor(img2, gray2, opencv_imgproc.COLOR_BGR2GRAY);

        // Parameters for histogram calculation
        int dims = 1;                      // number of dimensions (1 for grayscale)
        int[] channels = new int[]{0};       // we are working with a single channel
        Mat mask = new Mat();              // no mask is used

        // Output histograms
        Mat hist1 = new Mat();
        Mat hist2 = new Mat();

        int histSize = 256;                // number of bins
        int[] histSizeArr = new int[]{histSize};
        // IMPORTANT: Use a 2D array for ranges, one per dimension.
        float[] ranges = {0f, 256f};

        // Calculate the histograms using the native signature that expects a 2D ranges array.
        // Mat var0, int var1, int[] var2, Mat var3, Mat var4, int var5, int[] var6, float[] var7);
        opencv_imgproc.calcHist(gray1, dims, channels, mask, hist1, dims, histSizeArr, ranges);
        opencv_imgproc.calcHist(gray2, dims, channels, mask, hist2, dims, histSizeArr, ranges);

        // Normalize the histograms
        normalize(hist1, hist1, 0, 1, opencv_core.NORM_MINMAX, -1, null);
        normalize(hist2, hist2, 0, 1, opencv_core.NORM_MINMAX, -1, null);

        // Compare the histograms using correlation (1.0 = perfect match)
        return opencv_imgproc.compareHist(hist1, hist2, opencv_imgproc.HISTCMP_CORREL);
    }

    public static Double similarityBase64(String base64Image1, String base64Image2)
    {
        // Decode the Base64 strings into byte arrays.
        byte[] imageBytes1 = Base64.getDecoder().decode(base64Image1);
        byte[] imageBytes2 = Base64.getDecoder().decode(base64Image2);

        // Create a one-row Mat for each image (the encoded bytes).
        Mat buf1 = new Mat(1, imageBytes1.length, opencv_core.CV_8UC1);
        buf1.data().put(imageBytes1);
        Mat buf2 = new Mat(1, imageBytes2.length, opencv_core.CV_8UC1);
        buf2.data().put(imageBytes2);

        // Decode the images from the byte buffers.
        Mat img1 = opencv_imgcodecs.imdecode(buf1, opencv_imgcodecs.IMREAD_COLOR);
        Mat img2 = opencv_imgcodecs.imdecode(buf2, opencv_imgcodecs.IMREAD_COLOR);

        if (img1.empty() || img2.empty())
        {
            System.err.println("Error: Could not decode one or both images.");
            return null;
        }

        // Convert to grayscale.
        Mat gray1 = new Mat();
        Mat gray2 = new Mat();
        opencv_imgproc.cvtColor(img1, gray1, opencv_imgproc.COLOR_BGR2GRAY);
        opencv_imgproc.cvtColor(img2, gray2, opencv_imgproc.COLOR_BGR2GRAY);

        // Parameters for histogram calculation.
        int dims = 1;                      // one-dimensional histogram (grayscale)
        int[] channels = new int[]{0};       // single channel
        Mat mask = new Mat();              // no mask

        // Output histograms.
        Mat hist1 = new Mat();
        Mat hist2 = new Mat();

        int histSize = 256;                // number of bins
        int[] histSizeArr = new int[]{histSize};
        float[] ranges = {0f, 256f};         // intensity range

        // Calculate histograms.
        opencv_imgproc.calcHist(gray1, dims, channels, mask, hist1, dims, histSizeArr, ranges);
        opencv_imgproc.calcHist(gray2, dims, channels, mask, hist2, dims, histSizeArr, ranges);

        // Normalize the histograms to the range [0, 1].
        normalize(hist1, hist1, 0, 1, opencv_core.NORM_MINMAX, -1, null);
        normalize(hist2, hist2, 0, 1, opencv_core.NORM_MINMAX, -1, null);

        // Compare histograms using the correlation method (1.0 = perfect match).
        return opencv_imgproc.compareHist(hist1, hist2, opencv_imgproc.HISTCMP_CORREL);
    }
}

