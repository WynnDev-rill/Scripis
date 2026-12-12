package dev.scripis;
import android.os.ParcelFileDescriptor;

interface IPackageInstaller {
    String apply(in ParcelFileDescriptor source) = 0;
    void destroy() = 16777114;
}
