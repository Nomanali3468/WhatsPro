// BoostifyIIFace.aidl
package com.wizdom13.boostify.xposed.bridge;

import android.os.ParcelFileDescriptor;
import java.util.List;

// Declare any non-default types here with import statements

interface BoostifyIIFace {
    /**
     * Demonstrates some basic types that you can use as parameters
     * and return values in AIDL.
     */
    ParcelFileDescriptor openFile(String path, boolean create);

    boolean createDir(String path);

    List listFiles(String path);

}