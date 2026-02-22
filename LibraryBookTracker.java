import java.nio.file.*;
import java.io.IOException;
import java.util.List;

public class LibraryBookTracker {

    // ===== Output formatting =====
    private static final int W_TITLE = 30;
    private static final int W_AUTHOR = 20;
    private static final int W_ISBN = 15;
    private static final int W_COPIES = 5;

    // stats[0]=validRecords, stats[1]=searchResults, stats[2]=booksAdded, stats[3]=errors
    private static final int IDX_VALID = 0;
    private static final int IDX_SEARCH = 1;
    private static final int IDX_ADDED = 2;
    private static final int IDX_ERRORS = 3;

    public static void main(String[] args) {

        Path catalogPath = null;
        Path errorLogPath = null;

        // shared stats between threads (join() gives visibility, so no need for AtomicInteger هنا)
        final int[] stats = new int[4];

        try {
            // 1) Check arguments length
            if (args.length < 2) {
                throw new CatalogExceptions.InsufficientArgumentsException(
                        "Two arguments required: <catalogFile.txt> <operation>"
                );
            }

            // 2) Validate catalog file name
            if (!args[0].endsWith(".txt")) {
                throw new CatalogExceptions.InvalidFileNameException(
                        "Catalog file must end with .txt"
                );
            }

            catalogPath = Paths.get(args[0]);
            Path parentDir = catalogPath.getParent();

            // 3) Auto-create directories and file if needed
            if (parentDir != null && !Files.exists(parentDir)) {
                Files.createDirectories(parentDir);
            }
            if (!Files.exists(catalogPath)) {
                Files.createFile(catalogPath);
            }

            // errors.log in same directory
            errorLogPath = (parentDir == null)
                    ? Paths.get("errors.log")
                    : parentDir.resolve("errors.log");

            // ONE shared manager => shared catalog list inside it
            CatalogManager manager = new CatalogManager(catalogPath, errorLogPath);

            // =========================
            // Thread 1: FileReader
            // =========================
            Thread fileThread = new Thread(new FileReaderTask(manager, stats), "FileReader");
            fileThread.start();
            fileThread.join(); // WAIT until Thread 1 finishes completely

            // =========================
            // Thread 2: OperationAnalyzer
            // =========================
            Thread opThread = new Thread(new OperationAnalyzerTask(manager, args[1], stats), "OperationAnalyzer");
            opThread.start();
            opThread.join(); // WAIT until Thread 2 finishes completely

        } catch (CatalogExceptions.BookCatalogException e) {
            stats[IDX_ERRORS]++;

            if (errorLogPath != null) {
                CatalogManager.quickLog(errorLogPath,
                        (args.length > 1 ? args[1] : ""),
                        e);
            }
            System.out.println("Error: " + e.getMessage());

        } catch (IOException e) {
            stats[IDX_ERRORS]++;
            if (errorLogPath != null) {
                CatalogManager.quickLog(errorLogPath, "I/O", e);
            }
            System.out.println("I/O Error: " + e.getMessage());

        } catch (InterruptedException e) {
            // join() can throw InterruptedException
            stats[IDX_ERRORS]++;
            if (errorLogPath != null) {
                CatalogManager.quickLog(errorLogPath, "Interrupted", e);
            }
            System.out.println("Interrupted: " + e.getMessage());
            Thread.currentThread().interrupt();

        } finally {
            // 6) Statistics (after BOTH threads finish)
            System.out.println();
            System.out.println("Valid records processed: " + stats[IDX_VALID]);
            System.out.println("Search results: " + stats[IDX_SEARCH]);
            System.out.println("Books added: " + stats[IDX_ADDED]);
            System.out.println("Errors encountered: " + stats[IDX_ERRORS]);

            // 7) Mandatory final message
            System.out.println();
            System.out.println("Thank you for using the Library Book Tracker.");
        }
    }

    // ===== Thread 1 Task =====
    private static class FileReaderTask implements Runnable {
        private final CatalogManager manager;
        private final int[] stats;

        FileReaderTask(CatalogManager manager, int[] stats) {
            this.manager = manager;
            this.stats = stats;
        }

        @Override
        public void run() {
            try {
                // loadCatalog logs bad lines and continues
                int valid = manager.loadCatalog();
                stats[IDX_VALID] = valid;
                stats[IDX_ERRORS] += manager.getLoadErrorsCount();
            } catch (IOException e) {
                stats[IDX_ERRORS]++;
                // manager knows where errors.log is, but loadCatalog IO failure is serious
                // log it using quickLog if you want, but manager may already handle some cases
                System.out.println("I/O Error while reading catalog: " + e.getMessage());
            }
        }
    }

    // ===== Thread 2 Task =====
    private static class OperationAnalyzerTask implements Runnable {
        private final CatalogManager manager;
        private final String operation;
        private final int[] stats;

        OperationAnalyzerTask(CatalogManager manager, String operation, int[] stats) {
            this.manager = manager;
            this.operation = operation;
            this.stats = stats;
        }

        @Override
        public void run() {
            try {
                if (operation.matches("\\d{13}")) {
                    // ISBN search
                    printHeader();
                    Book found = manager.searchByIsbn(operation); // may throw DuplicateISBNException
                    if (found != null) {
                        printBook(found);
                        stats[IDX_SEARCH] = 1;
                    }

                } else if (operation.split(":", -1).length == 4) {
                    // Add book
                    Book added = manager.addBook(operation); // parse+validate+sort+write
                    printHeader();
                    printBook(added);
                    stats[IDX_ADDED] = 1;

                } else {
                    // Title keyword search
                    printHeader();
                    List<Book> results = manager.searchByTitle(operation);
                    for (Book b : results) {
                        printBook(b);
                        stats[IDX_SEARCH]++;
                    }
                }

            } catch (CatalogExceptions.BookCatalogException e) {
                stats[IDX_ERRORS]++;
                // log invalid operation argument
                // manager already has log path; but quickLog needs path -> manager handles logging in its methods too.
                System.out.println("Error: " + e.getMessage());

            } catch (IOException e) {
                stats[IDX_ERRORS]++;
                System.out.println("I/O Error: " + e.getMessage());
            }
        }
    }

    // ===== Printing helpers =====
    private static void printHeader() {
        System.out.printf(
                "%-" + W_TITLE + "s %-" + W_AUTHOR + "s %-" + W_ISBN + "s %" + W_COPIES + "s%n",
                "Title", "Author", "ISBN", "Copies"
        );
        System.out.println("-".repeat(W_TITLE + W_AUTHOR + W_ISBN + W_COPIES + 3));
    }

    private static void printBook(Book b) {
        System.out.printf(
                "%-" + W_TITLE + "s %-" + W_AUTHOR + "s %-" + W_ISBN + "s %" + W_COPIES + "d%n",
                shorten(b.getTitle(), W_TITLE),
                shorten(b.getAuthor(), W_AUTHOR),
                shorten(b.getIsbn(), W_ISBN),
                b.getCopies()
        );
    }

    private static String shorten(String s, int max) {
        if (s.length() <= max) return s;
        return s.substring(0, max - 1) + "…";
    }
}