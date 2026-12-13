package dev.scripis;
import dev.scripis.ICommit;
import android.os.ParcelFileDescriptor;

interface IPackageInstaller {
    String apply(in ParcelFileDescriptor source, in ParcelFileDescriptor previous, in ParcelFileDescriptor next, String id, boolean restore, ICommit commit) = 0;
    void destroyIadb() = 57320;
    void destroy() = 16777114;
}
