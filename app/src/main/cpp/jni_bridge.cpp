#include <jni.h>
#include <opencv2/opencv.hpp>
#include <android/bitmap.h>
#include <vector>

extern std::vector<float> Detect(const cv::Mat& bgr);

extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_fish_deltavision_Detector_detect(JNIEnv* env, jobject thiz, jobject bitmap) {
    AndroidBitmapInfo info;
    void* pixels;
    if (AndroidBitmap_getInfo(env, bitmap, &info) < 0 || info.format != ANDROID_BITMAP_FORMAT_RGBA_8888) return nullptr;
    if (AndroidBitmap_lockPixels(env, bitmap, &pixels) < 0) return nullptr;

    cv::Mat rgba(info.height, info.width, CV_8UC4, pixels);
    cv::Mat bgr;
    cv::cvtColor(rgba, bgr, cv::COLOR_RGBA2BGR);

    std::vector<float> results = Detect(bgr);
    AndroidBitmap_unlockPixels(env, bitmap);

    jfloatArray ret = env->NewFloatArray(results.size());
    env->SetFloatArrayRegion(ret, 0, results.size(), results.data());
    return ret;
}
