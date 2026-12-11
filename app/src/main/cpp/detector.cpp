#include <opencv2/opencv.hpp>
#include <vector>
#include <algorithm>

std::vector<float> Detect(const cv::Mat& bgr) {
    std::vector<float> results;
    if (bgr.empty()) return results;

    int full_w = bgr.cols;
    int full_h = bgr.rows;

    // 1. ROI 裁剪 (忽略顶部15%和底部20%)
    int roi_y1 = full_h * 0.15;
    int roi_y2 = full_h * 0.80;
    cv::Rect roi(0, roi_y1, full_w, roi_y2 - roi_y1);
    cv::Mat roi_img = bgr(roi);

    // 2. HSV 提取黄橙色
    cv::Mat hsv, mask;
    cv::cvtColor(roi_img, hsv, cv::COLOR_BGR2HSV);
    cv::inRange(hsv, cv::Scalar(10, 100, 80), cv::Scalar(40, 255, 255), mask);

    // 3. 形态学闭运算
    cv::Mat kernel = cv::getStructuringElement(cv::MORPH_RECT, cv::Size(5, 5));
    cv::morphologyEx(mask, mask, cv::MORPH_CLOSE, kernel);

    // 4. 找轮廓
    std::vector<std::vector<cv::Point>> contours;
    cv::findContours(mask, contours, cv::RETR_EXTERNAL, cv::CHAIN_APPROX_SIMPLE);

    std::vector<cv::Rect> valid_rects;
    float roi_area = full_w * (roi_y2 - roi_y1);

    for (const auto& c : contours) {
        cv::Rect rect = cv::boundingRect(c);
        float area = rect.width * rect.height;
        float aspect = (float)rect.height / rect.width;

        // 5. 几何过滤 (剔除红箱子和横条)
        if (area > 200 && area < roi_area * 0.2 && aspect >= 1.4 && aspect <= 5.0) {
            valid_rects.push_back(rect);
        }
    }

    // 6. 碎框合并
    bool merged = true;
    while (merged) {
        merged = false;
        std::vector<cv::Rect> next_rects;
        std::vector<bool> used(valid_rects.size(), false);
        for (size_t i = 0; i < valid_rects.size(); ++i) {
            if (used[i]) continue;
            cv::Rect current = valid_rects[i];
            used[i] = true;
            for (size_t j = i + 1; j < valid_rects.size(); ++j) {
                if (used[j]) continue;
                cv::Rect inter = current & valid_rects[j];
                if (inter.area() > 0 || (current.x + current.width + 10 > valid_rects[j].x && current.x < valid_rects[j].x + valid_rects[j].width + 10)) {
                    current = current | valid_rects[j];
                    used[j] = true;
                    merged = true;
                }
            }
            next_rects.push_back(current);
        }
        valid_rects = next_rects;
    }

    // 7. EMA 防抖 (上一帧占80%，当前帧占20%)
    static std::vector<cv::Rect> prev_rects;
    std::vector<cv::Rect> smoothed_rects;

    for (const auto& cur : valid_rects) {
        bool matched = false;
        for (auto& prev : prev_rects) {
            cv::Rect inter = cur & prev;
            float iou = (float)inter.area() / (cur.area() + prev.area() - inter.area());
            if (iou > 0.2f) {
                prev.x = prev.x * 0.8 + cur.x * 0.2;
                prev.y = prev.y * 0.8 + cur.y * 0.2;
                prev.width = prev.width * 0.8 + cur.width * 0.2;
                prev.height = prev.height * 0.8 + cur.height * 0.2;
                smoothed_rects.push_back(prev);
                matched = true;
                break;
            }
        }
        if (!matched) smoothed_rects.push_back(cur);
    }
    prev_rects = smoothed_rects;

    // 8. 输出归一化坐标
    for (const auto& rect : smoothed_rects) {
        results.push_back((float)rect.x / full_w);
        results.push_back((float)(rect.y + roi_y1) / full_h);
        results.push_back((float)(rect.x + rect.width) / full_w);
        results.push_back((float)(rect.y + rect.height + roi_y1) / full_h);
        results.push_back(1.0f);
    }
    return results;
}
