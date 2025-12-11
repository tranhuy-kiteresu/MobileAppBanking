package com.example.myapplication.utils;

import android.content.Context;
import android.graphics.Bitmap;

import org.tensorflow.lite.DataType;
import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.support.common.FileUtil;
import org.tensorflow.lite.support.common.ops.NormalizeOp;
import org.tensorflow.lite.support.image.ImageProcessor;
import org.tensorflow.lite.support.image.TensorImage;
import org.tensorflow.lite.support.image.ops.ResizeOp;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.MappedByteBuffer;

public class FaceRecognitionHelper {

    private Interpreter interpreter;
    private final int INPUT_SIZE = 112; // Kích thước chuẩn của MobileFaceNet
    private final int OUTPUT_SIZE = 192; // Kích thước vector đặc trưng

    public FaceRecognitionHelper(Context context) throws IOException {
        Interpreter.Options options = new Interpreter.Options();
        // Load model từ thư mục assets
        MappedByteBuffer modelFile = FileUtil.loadMappedFile(context, "mobile_face_net.tflite");
        interpreter = new Interpreter(modelFile, options);
    }

    // Hàm chính: So sánh 2 ảnh và trả về độ sai lệch (Distance)
    // Distance càng nhỏ -> Càng giống nhau (Dưới 1.0 là cùng 1 người)
    public float compareFaces(Bitmap bitmap1, Bitmap bitmap2) {
        float[] embedding1 = getFaceEmbedding(bitmap1);
        float[] embedding2 = getFaceEmbedding(bitmap2);
        return calculateEuclideanDistance(embedding1, embedding2);
    }

    private float[] getFaceEmbedding(Bitmap bitmap) {
        // 1. Xử lý ảnh (Resize về 112x112 và Chuẩn hóa)
        ImageProcessor imageProcessor = new ImageProcessor.Builder()
                .add(new ResizeOp(INPUT_SIZE, INPUT_SIZE, ResizeOp.ResizeMethod.BILINEAR))
                .add(new NormalizeOp(0f, 255f)) // Đưa pixel về khoảng [0, 1]
                .build();

        TensorImage tensorImage = new TensorImage(DataType.FLOAT32);
        tensorImage.load(bitmap);
        tensorImage = imageProcessor.process(tensorImage);

        // 2. Tạo Buffer chứa kết quả
        ByteBuffer outputBuffer = ByteBuffer.allocateDirect(4 * OUTPUT_SIZE); // 4 bytes * 192
        outputBuffer.order(java.nio.ByteOrder.nativeOrder());

        // 3. Chạy AI
        // MobileFaceNet output là [1, 192]
        float[][] output = new float[1][OUTPUT_SIZE];
        interpreter.run(tensorImage.getBuffer(), output);

        return output[0];
    }

    // Tính khoảng cách Euclidean
    private float calculateEuclideanDistance(float[] e1, float[] e2) {
        float sum = 0;
        for (int i = 0; i < e1.length; i++) {
            float diff = e1[i] - e2[i];
            sum += diff * diff;
        }
        return (float) Math.sqrt(sum);
    }
}