package com.cloudpos.scandemo;

import android.content.Context;
import android.graphics.Bitmap;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.cloudpos.DeviceException;
import com.cloudpos.advance.ext.POSTerminalAdvance;
import com.cloudpos.advance.ext.scanner.IScanCallBack;
import com.cloudpos.advance.ext.scanner.IScannerDevice;
import com.cloudpos.advance.ext.scanner.ScanParameter;
import com.cloudpos.advance.ext.scanner.ScanResult;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.journeyapps.barcodescanner.BarcodeEncoder;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity implements View.OnClickListener {


    private CameraManager manager;
    private Button mStartScan, mGenerateQRCode;
    private TextView mText;
    private ImageView mPic;
    String cameraId = "0";
    private Context context;
    private IScannerDevice scannerDevice;
    private final ExecutorService executor = Executors.newFixedThreadPool(4);

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        initView();
        manager = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
        cameraId = listCameras();
        scannerDevice = POSTerminalAdvance.getInstance().getScannerDevice();
        initScan();
    }

    private void initScan() {
        runOnBackgroundThread(() -> {
            try {
                scannerDevice.open(this);
            } catch (DeviceException e) {
                e.printStackTrace();
            }
        });
    }

    private void initView() {
        mStartScan = findViewById(R.id.startScan);
        mGenerateQRCode = findViewById(R.id.generateqrcode);
        mPic = findViewById(R.id.imageView);
        mText = findViewById(R.id.codeText);
        mGenerateQRCode.setOnClickListener(this);
        mStartScan.setOnClickListener(this);
        context = this;
    }

    private void runOnBackgroundThread(Runnable task) {
        executor.execute(task);
    }

    private void shutdown() {
        executor.shutdown();
    }

    @Override
    public void onClick(View v) {
        switch (v.getId()) {
            case R.id.startScan:
                try {
                    int cameraCount = manager.getCameraIdList().length;
                    if (cameraCount != 0) {
                        startCameraService();
                    } else {
                        Toast.makeText(this, "no camera,pls check!", Toast.LENGTH_SHORT).show();
                    }
                } catch (CameraAccessException e) {
                    e.printStackTrace();
                }
                break;
            case R.id.generateqrcode:
                Bitmap qrBitmap = generateQRCode("wizarpos", 300);
                mPic.setImageBitmap(qrBitmap);
                break;
        }
    }

    public String listCameras() {
        String id = "0";
        CameraManager cameraManager = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
        try {
            for (String cameraId : cameraManager.getCameraIdList()) {
                CameraCharacteristics characteristics = cameraManager.getCameraCharacteristics(cameraId);
                Integer lensFacing = characteristics.get(CameraCharacteristics.LENS_FACING);

                if (lensFacing != null) {
                    if (lensFacing == CameraCharacteristics.LENS_FACING_BACK) {
                        id = cameraId;
                        Log.i("camera", "Camera ID " + cameraId + " is BACK-facing");
                    } else if (lensFacing == CameraCharacteristics.LENS_FACING_FRONT) {
                        Log.i("camera", "Camera ID " + cameraId + " is FRONT-facing");
                    }
//                    else if (lensFacing == CameraCharacteristics.LENS_FACING_EXTERNAL) {
//                        Log.i("camera","Camera ID " + cameraId + " is EXTERNAL");
//                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return id;
    }

    public Bitmap generateQRCode(String content, int size) {
        try {
            BarcodeEncoder barcodeEncoder = new BarcodeEncoder();
            Bitmap bitmap = barcodeEncoder.encodeBitmap(content, BarcodeFormat.QR_CODE, size, size);
            return bitmap;
        } catch (WriterException e) {
            e.printStackTrace();
            return null;
        }
    }

    public void startCameraService() {
        ScanParameter parameter = new ScanParameter();
        parameter.set(ScanParameter.KEY_UI_WINDOW_TOP, 180);
        parameter.set(ScanParameter.KEY_UI_WINDOW_LEFT, 40);
        parameter.set(ScanParameter.KEY_UI_WINDOW_WIDTH, 240);
        parameter.set(ScanParameter.KEY_UI_WINDOW_HEIGHT, 240);
        parameter.set(ScanParameter.KEY_SCAN_SECTION_WIDTH, 240);
        parameter.set(ScanParameter.KEY_SCAN_SECTION_HEIGHT, 240);
        parameter.set(ScanParameter.KEY_SCAN_MODE, "overlay");
        parameter.set(ScanParameter.KEY_ENABLE_SWITCH_ICON, false);
        parameter.set(ScanParameter.KEY_CAMERA_INDEX, Integer.parseInt(cameraId));
        runOnBackgroundThread(new Runnable() {
            @Override
            public void run() {
                try {
                    scannerDevice.startScan(parameter, new IScanCallBack() {

                        @Override
                        public void foundBarcode(ScanResult scanResult) {
                            try {
                                scannerDevice.stopScan();
                            } catch (DeviceException e) {
                                e.printStackTrace();
                            }
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    mText.setText(scanResult.getText());
                                }
                            });

                        }
                    });
                } catch (DeviceException e) {
                    e.printStackTrace();
                }
            }
        });


    }

    @Override
    public void onBackPressed() {
        super.onBackPressed();
        runOnBackgroundThread(new Runnable() {
            @Override
            public void run() {
                try {
                    scannerDevice.stopScan();
                } catch (DeviceException e) {
                    e.printStackTrace();
                }
            }
        });

    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        runOnBackgroundThread(new Runnable() {
            @Override
            public void run() {
                try {
                    scannerDevice.close();
                    shutdown();
                } catch (DeviceException e) {
                    e.printStackTrace();
                }
            }
        });
    }
}
