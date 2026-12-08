package dev.g4stein.swadeshpay;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import com.google.zxing.qrcode.QRCodeWriter;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class QrFixtureTest {
    @Test public void offlineQrPixelsRoundTripToPracticePayee() throws Exception {
        int size=240;
        BitMatrix m=new QRCodeWriter().encode(Payment.DEMO_URI,BarcodeFormat.QR_CODE,size,size);
        int[] pixels=new int[size*size];
        for(int y=0;y<size;y++)for(int x=0;x<size;x++)pixels[y*size+x]=m.get(x,y)?0x172920:0xffffff;
        BinaryBitmap bitmap=new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(size,size,pixels)));
        Payment result=Payment.parse(new QRCodeReader().decode(bitmap).getText());
        assertEquals("demo@invalid",result.vpa);
        assertEquals("150.00",result.amount);
    }
}
