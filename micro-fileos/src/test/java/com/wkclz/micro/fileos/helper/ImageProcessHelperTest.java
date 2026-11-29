package com.wkclz.micro.fileos.helper;

import com.wkclz.micro.fileos.bean.dto.ImageProcessParam;
import com.wkclz.micro.fileos.bean.enums.OssSpEnum;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 图片处理参数构建测试
 */
class ImageProcessHelperTest {

    private final ImageProcessHelper helper = new ImageProcessHelper();

    @Test
    void buildOssProcessParamShouldReturnNullOnEmpty() {
        assertNull(helper.buildOssProcessParam(null));
        assertNull(helper.buildOssProcessParam(new ImageProcessParam()));
    }

    @Test
    void buildOssProcessParamShouldBuildResize() {
        ImageProcessParam param = new ImageProcessParam();
        ImageProcessParam.ResizeParam resize = new ImageProcessParam.ResizeParam();
        resize.setMode("lfit");
        resize.setWidth(200);
        resize.setHeight(100);
        param.setResize(resize);
        assertEquals("image/resize,m_lfit,w_200,h_100", helper.buildOssProcessParam(param));
    }

    @Test
    void buildOssProcessParamShouldBuildCrop() {
        ImageProcessParam param = new ImageProcessParam();
        ImageProcessParam.CropParam crop = new ImageProcessParam.CropParam();
        crop.setX(10);
        crop.setY(20);
        crop.setWidth(300);
        crop.setHeight(400);
        param.setCrop(crop);
        assertEquals("image/crop,x_10,y_20,w_300,h_400", helper.buildOssProcessParam(param));
    }

    @Test
    void buildOssProcessParamShouldBuildWatermarkWithBase64Text() {
        ImageProcessParam param = new ImageProcessParam();
        ImageProcessParam.WatermarkParam watermark = new ImageProcessParam.WatermarkParam();
        watermark.setText("水印");
        watermark.setPosition("se");
        watermark.setOpacity(80);
        watermark.setFontSize(24);
        param.setWatermark(watermark);
        String result = helper.buildOssProcessParam(param);
        assertEquals("image/watermark,text_5rC05Y2w,g_se,t_80,size_24", result);
    }

    @Test
    void buildOssProcessParamShouldCombineCropAndWatermark() {
        ImageProcessParam param = new ImageProcessParam();
        ImageProcessParam.CropParam crop = new ImageProcessParam.CropParam();
        crop.setX(1);
        param.setCrop(crop);
        ImageProcessParam.WatermarkParam watermark = new ImageProcessParam.WatermarkParam();
        watermark.setText("水印");
        param.setWatermark(watermark);
        assertEquals("image/crop,x_1/image/watermark,text_5rC05Y2w", helper.buildOssProcessParam(param));
    }

    @Test
    void buildOssProcessParamShouldCombineSections() {
        ImageProcessParam param = new ImageProcessParam();
        ImageProcessParam.ResizeParam resize = new ImageProcessParam.ResizeParam();
        resize.setWidth(100);
        param.setResize(resize);
        ImageProcessParam.CropParam crop = new ImageProcessParam.CropParam();
        crop.setX(1);
        param.setCrop(crop);
        assertEquals("image/resize,w_100/image/crop,x_1", helper.buildOssProcessParam(param));
    }

    @Test
    void buildProcessUrlShouldSkipWhenBaseOrParamBlank() {
        assertNull(helper.buildProcessUrl(null, new ImageProcessParam(), "ALI_OSS"));
        ImageProcessParam param = new ImageProcessParam();
        assertEquals("http://a.jpg", helper.buildProcessUrl("http://a.jpg", null, "ALI_OSS"));
        assertEquals("http://a.jpg", helper.buildProcessUrl("http://a.jpg", param, "ALI_OSS"));
    }

    @Test
    void buildProcessUrlShouldAppendProcessParamForAliOss() {
        ImageProcessParam param = new ImageProcessParam();
        ImageProcessParam.ResizeParam resize = new ImageProcessParam.ResizeParam();
        resize.setWidth(100);
        param.setResize(resize);

        assertEquals("http://a.jpg?x-oss-process=image/resize,w_100",
            helper.buildProcessUrl("http://a.jpg", param, OssSpEnum.ALI_OSS.name()));
        // 已带查询参数用 & 连接
        assertEquals("http://a.jpg?x=1&x-oss-process=image/resize,w_100",
            helper.buildProcessUrl("http://a.jpg?x=1", param, OssSpEnum.ALI_OSS.name()));
    }

    @Test
    void buildProcessUrlShouldReturnOriginalUrlForNonAliOss() {
        ImageProcessParam param = new ImageProcessParam();
        ImageProcessParam.ResizeParam resize = new ImageProcessParam.ResizeParam();
        resize.setWidth(100);
        param.setResize(resize);

        assertEquals("http://a.jpg",
            helper.buildProcessUrl("http://a.jpg", param, OssSpEnum.AWS_S3.name()));
    }

}
