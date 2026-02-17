import java.io.*;
import java.text.SimpleDateFormat;
import java.util.Stack;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FileManagerFunctions {
    protected File currentDirectory;
    protected Stack<File> directoryHistory = new Stack<>();
    protected final ConcurrentHashMap<File, String> metadataCache = new ConcurrentHashMap<>();
    protected static final ExecutorService threadPool = Executors.newCachedThreadPool();

    // Recursively deletes a directory and its contents (Buffered version)
    protected void deleteDirectoryRecursively(File dir) throws IOException {
        File[] allContents = dir.listFiles();
        if (allContents != null) {
            for (File file : allContents) {
                if (file.isDirectory()) {
                    deleteDirectoryRecursively(file);
                } else {
                    if (!file.delete()) {
                        throw new IOException("Failed to delete file: " + file.getAbsolutePath());
                    }
                }
            }
        }
        if (!dir.delete()) {
            throw new IOException("Failed to delete directory: " + dir.getAbsolutePath());
        }
    }

    // Utility method to recursively copy directories (Buffered version)
     protected void copyDirectory(File source, File target) throws IOException {
        if (!target.exists()) {
            if (!target.mkdirs()) {
                throw new IOException("Failed to create directory: " + target.getAbsolutePath());
            }
        }
        File[] files = source.listFiles();
        if (files != null) {
            for (File file : files) {
                File dest = new File(target, file.getName());
                if (file.isDirectory()) {
                    copyDirectory(file, dest);
                } else {
                    copyFileBuffered(file, dest);
                }
            }
        }
    } 

    // Buffered file copy
    protected void copyFileBuffered(File source, File dest) throws IOException {
        try (BufferedInputStream in = new BufferedInputStream(new FileInputStream(source));
             BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(dest))) {
            byte[] buffer = new byte[8192];
            int len;
            while ((len = in.read(buffer)) > 0) {
                out.write(buffer, 0, len);
            }
        }
    }

    // Buffered get folder size
    protected long getFolderSize(File folder) {
        final long[] size = {0};
        File[] files = folder.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isFile()) {
                    size[0] += file.length();
                } else if (file.isDirectory()) {
                    size[0] += getFolderSize(file);
                }
            }
        }
        return size[0];
    }

    // Buffered move (uses copy + delete)
    protected void moveFileBuffered(File source, File dest) throws IOException {
        copyFileBuffered(source, dest);
        if (!source.delete()) {
            throw new IOException("Failed to delete original file after move: " + source.getAbsolutePath());
        }
    }

    protected String getCreationTime(File file) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(file.lastModified());
    }

    protected static String readableFileSize(long size) {
        if (size <= 0) return "0 B";
        final String[] units = new String[]{"B", "KB", "MB", "GB", "TB"};
        int digitGroups = (int) (Math.log10(size) / Math.log10(1024));
        return String.format("%.1f %s", size / Math.pow(1024, digitGroups), units[digitGroups]);
    }
}