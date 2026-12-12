package dev.scripis;
import android.os.ParcelFileDescriptor;
interface ICommit {
    boolean publish();
    ParcelFileDescriptor openPackage(String id);
}
