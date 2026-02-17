import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Stack;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileSystemView;
import javax.swing.tree.*;


public class FileManager extends FileManagerFunctions {
    private JFrame frame;
    private JList<File> fileList;
    private DefaultListModel<File> listModel;
    private JTextField pathField, searchField;
    private JTextArea previewArea;
    private JLabel statusLabel;
    private JProgressBar progressBar;

    private JTree directoryTree;
    private DefaultTreeModel treeModel;
    private JPanel leftPanel;

    private static final int SEARCH_RESULT_LIMIT = 1000;
    private int searchResultCount = 0;

    private File clipboardFile = null;
    private boolean clipboardIsMove = false;

    private int iconBoxSize = 100; 
    private JButton increaseIconSizeButton;
    private JButton decreaseIconSizeButton;
    private JComboBox<String> sortCombo;
    private JComboBox<String> searchScopeCombo; 

    public FileManager() {
        frame = new JFrame("FILE MANAGER");
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        frame.setSize(1100, 700);
        frame.setLocationRelativeTo(null);

        directoryHistory = new Stack<>();

       
        JPanel topPanel = new JPanel(new BorderLayout(5, 5));
        topPanel.setBorder(new EmptyBorder(5,5,5,5));

        JButton backButton = new JButton("\u25C0");
        topPanel.add(backButton, BorderLayout.WEST);

        pathField = new JTextField();
        topPanel.add(pathField, BorderLayout.CENTER);

        JButton goButton = new JButton("Go");
        topPanel.add(goButton, BorderLayout.EAST);

        JPanel searchPanel = new JPanel(new BorderLayout(5, 5));

       
        JLabel searchLabel = new JLabel("Search:");
        searchLabel.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        searchPanel.add(searchLabel, BorderLayout.WEST);

        searchField = new JTextField();
        searchField.setPreferredSize(new Dimension(120, 28)); 
        searchField.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        searchField.setToolTipText("Type to search files...");

        String[] filterOptions = new String[] {"All files", "*.txt", "*.java", "*.pdf", "*.png", "*.jpg"};
        JComboBox<String> filterCombo = new JComboBox<>(filterOptions);
        filterCombo.setPreferredSize(new Dimension(100, 28));
        filterCombo.setFont(new Font("Segoe UI", Font.PLAIN, 14));

        //  search scope 
        String[] searchScopes = {"Current directory", "All directories"};
        searchScopeCombo = new JComboBox<>(searchScopes);
        searchScopeCombo.setPreferredSize(new Dimension(120, 28));
        searchScopeCombo.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        // 

        JPanel searchControls = new JPanel(new BorderLayout(5, 5));
        searchControls.add(searchField, BorderLayout.CENTER);
        searchControls.add(filterCombo, BorderLayout.EAST);
       
        searchControls.add(searchScopeCombo, BorderLayout.WEST); 
      
        searchPanel.add(searchControls, BorderLayout.CENTER);

        topPanel.add(searchPanel, BorderLayout.SOUTH);

        leftPanel = new JPanel(new BorderLayout(5, 5));
        leftPanel.setBorder(new EmptyBorder(5,5,5,5));

        DefaultMutableTreeNode rootNode = new DefaultMutableTreeNode("This PC");

        File[] roots = File.listRoots();
        for (File root : roots) {
            DefaultMutableTreeNode driveNode = new DefaultMutableTreeNode(new FileNode(root));
            if (root.isDirectory() && root.listFiles(File::isDirectory) != null && root.listFiles(File::isDirectory).length > 0) {
                driveNode.add(new DefaultMutableTreeNode(Boolean.TRUE));
            }
            rootNode.add(driveNode);
        }

        treeModel = new DefaultTreeModel(rootNode);
        directoryTree = new JTree(treeModel);
        directoryTree.setRootVisible(true);
        directoryTree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
        directoryTree.setCellRenderer(new FileTreeCellRenderer());

        JScrollPane treeScroll = new JScrollPane(directoryTree);
        treeScroll.setPreferredSize(new Dimension(300, 0));

        listModel = new DefaultListModel<>();
        fileList = new JList<>(listModel);
        fileList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        fileList.setCellRenderer(new FileListCellRenderer());
        fileList.setComponentPopupMenu(createFileListPopupMenu());

      
        fileList.setLayoutOrientation(JList.HORIZONTAL_WRAP);
        fileList.setVisibleRowCount(-1); 
        fileList.setFixedCellWidth(iconBoxSize); 
        fileList.setFixedCellHeight(iconBoxSize); 

       
        JScrollPane listScroll = new JScrollPane(fileList);
        Dimension fixedListSize = new Dimension(600, 600); 
        listScroll.setMinimumSize(fixedListSize);
        listScroll.setMaximumSize(fixedListSize);

     
        listScroll.getVerticalScrollBar().setUnitIncrement(35);
        listScroll.getHorizontalScrollBar().setUnitIncrement(35);

        JSplitPane leftSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, treeScroll, listScroll);
        leftSplit.setDividerLocation(300); 
        leftPanel.add(leftSplit, BorderLayout.CENTER);

        previewArea = new JTextArea();
        previewArea.setFont(new Font("Monospaced", Font.PLAIN, 14));
        previewArea.setEditable(true);
        JScrollPane previewScrollPane = new JScrollPane(previewArea);
        previewScrollPane.setPreferredSize(new Dimension(480, 0));
        previewScrollPane.setBorder(BorderFactory.createTitledBorder("File Preview / Editor"));

        JPanel rightPanel = new JPanel(new BorderLayout(5,5));
        rightPanel.setBorder(new EmptyBorder(5,5,5,5));

        progressBar = new JProgressBar();
        progressBar.setIndeterminate(false);
        progressBar.setVisible(false);

        statusLabel = new JLabel(" Ready");
        statusLabel.setBorder(BorderFactory.createEtchedBorder());

        JPanel bottomWrapper = new JPanel(new BorderLayout(5,5));
        bottomWrapper.add(progressBar, BorderLayout.CENTER);
        bottomWrapper.add(statusLabel, BorderLayout.SOUTH);

        frame.add(topPanel, BorderLayout.NORTH);
        frame.add(leftPanel, BorderLayout.CENTER);
        frame.add(rightPanel, BorderLayout.EAST);
        frame.add(bottomWrapper, BorderLayout.SOUTH);

        currentDirectory = new File(System.getProperty("user.home"));
        pathField.setText(currentDirectory.getAbsolutePath());
        updateFileList();

        // Listeners
        directoryTree.addTreeSelectionListener(e -> {
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) directoryTree.getLastSelectedPathComponent();
            if (node == null) return;
            FileNode fn = (FileNode) node.getUserObject();
            if (fn != null) {
                File selectedDir = fn.getFile();
                if (selectedDir.isDirectory()) {
                    directoryHistory.push(currentDirectory);
                    currentDirectory = selectedDir;
                    pathField.setText(currentDirectory.getAbsolutePath());
                    updateFileList();
                    
                    if (node.getChildCount()==1) {
                        DefaultMutableTreeNode firstChild = (DefaultMutableTreeNode) node.getChildAt(0);
                        if (firstChild.getUserObject() == Boolean.TRUE) {
                            loadChildrenAsync(node);
                        }
                    }
                }
            }
        });

        fileList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                File selected = fileList.getSelectedValue();
                if (selected != null) {
                   
                    String name = selected.getName().toLowerCase();
                    long maxPreviewSize = 2 * 1024 * 1024;
                    if (!selected.isDirectory() &&
                        (name.endsWith(".txt") || name.endsWith(".java") || name.endsWith(".md") || name.endsWith(".log")) &&
                        selected.length() <= maxPreviewSize) {
                        loadFileContentAsync(selected);
                    } else {
                        previewArea.setText("");
                        previewArea.setEditable(false);
                    }
                }
            }
        });

        fileList.addMouseListener(new MouseAdapter() {
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    openFile();
                }
            }
        });

        backButton.addActionListener(e -> goBack());
        goButton.addActionListener(e -> navigateToDirectory());

        
       
        JPanel fileOpsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        JButton createFileButton = new JButton("New File");
        JButton createFolderButton = new JButton("New Folder");
        JButton editButton = new JButton("Edit");

        fileOpsPanel.add(createFileButton);
        fileOpsPanel.add(createFolderButton);
        fileOpsPanel.add(editButton);

        leftPanel.add(fileOpsPanel, BorderLayout.NORTH);

        createFileButton.addActionListener(e -> createFile());
        createFolderButton.addActionListener(e -> createFolder());
     
        editButton.addActionListener(e -> {
            File selected = fileList.getSelectedValue();
            if (selected == null || selected.isDirectory()) {
                statusLabel.setText("No file selected to edit.");
                return;
            }
            String name = selected.getName().toLowerCase();

           
            if (name.endsWith(".txt") || name.endsWith(".java") || name.endsWith(".md") || name.endsWith(".log") || name.endsWith(".csv")) {
                JDialog progressDialog = showProgressDialog("Loading file...");
                new Thread(() -> {
                    StringBuilder content = new StringBuilder();
                    try (BufferedReader reader = new BufferedReader(new FileReader(selected))) {
                        String line;
                        while ((line = reader.readLine()) != null) {
                            content.append(line).append("\n");
                        }
                    } catch (IOException ex) {
                        SwingUtilities.invokeLater(() -> {
                            progressDialog.dispose();
                            JOptionPane.showMessageDialog(frame, "Unable to load file: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                        });
                        return;
                    }
                    SwingUtilities.invokeLater(() -> {
                        progressDialog.dispose();
                        JTextArea editorArea = new JTextArea(content.toString());
                        editorArea.setFont(new Font("Monospaced", Font.PLAIN, 14));
                        JScrollPane editorScroll = new JScrollPane(editorArea);
                        editorScroll.setPreferredSize(new Dimension(600, 400));
                        int result = JOptionPane.showOptionDialog(
                            frame,
                            editorScroll,
                            "Edit: " + selected.getName(),
                            JOptionPane.OK_CANCEL_OPTION,
                            JOptionPane.PLAIN_MESSAGE,
                            null,
                            new String[]{"Save", "Cancel"},
                            "Save"
                        );
                        if (result == JOptionPane.OK_OPTION) {
                            JDialog saveDialog = showProgressDialog("Saving...");
                            new Thread(() -> {
                                boolean success = false;
                                try (BufferedWriter writer = new BufferedWriter(new FileWriter(selected))) {
                                    writer.write(editorArea.getText());
                                    success = true;
                                } catch (IOException ex) {
                                    SwingUtilities.invokeLater(() -> {
                                        saveDialog.dispose();
                                        JOptionPane.showMessageDialog(frame, "Failed to save file: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                                });
                            }
                            if (success) {
                                SwingUtilities.invokeLater(() -> {
                                    saveDialog.dispose();
                                    statusLabel.setText("File saved: " + selected.getName());
                                });
                            }
                        }).start();
                    }
                });
            }).start();
        }
       
        else if (name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".gif") || name.endsWith(".bmp")) {
            ImageIcon imageIcon = new ImageIcon(selected.getAbsolutePath());
            JLabel imageLabel = new JLabel(imageIcon);
            JScrollPane imageScroll = new JScrollPane(imageLabel);
            imageScroll.setPreferredSize(new Dimension(600, 400));
            JOptionPane.showMessageDialog(frame, imageScroll, "View: " + selected.getName(), JOptionPane.PLAIN_MESSAGE);
        }
     
        else {
            int choice = JOptionPane.showConfirmDialog(frame,
                    "This file type is not directly viewable, only .txt file can be edited. Open with the default application?",
                    "Open File", JOptionPane.YES_NO_OPTION);
            if (choice == JOptionPane.YES_OPTION) {
                JDialog progressDialog = showProgressDialog("Opening file...");
                new Thread(() -> {
                    try {
                        Desktop.getDesktop().open(selected);
                        SwingUtilities.invokeLater(() -> {
                            progressDialog.dispose();
                            statusLabel.setText("Opened: " + selected.getName());
                        });
                    } catch (IOException ex) {
                        SwingUtilities.invokeLater(() -> {
                            progressDialog.dispose();
                            JOptionPane.showMessageDialog(frame, "Failed to open file: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                        });
                    }
                }).start();
            }
        }
    });
        frame.setVisible(true);

        loadChildrenAsync(rootNode);

     
        searchField.addActionListener(e -> {
            searchFiles(filterCombo.getSelectedItem().toString());
        });

      
        increaseIconSizeButton = new JButton("+");
        decreaseIconSizeButton = new JButton("-");

        increaseIconSizeButton.setToolTipText("Increase icon size");
        decreaseIconSizeButton.setToolTipText("Decrease icon size");

        increaseIconSizeButton.addActionListener(e -> {
            if (iconBoxSize < 200) {  
                iconBoxSize += 20;
                updateIconBoxSize();
            }
        });
        decreaseIconSizeButton.addActionListener(e -> {
            if (iconBoxSize > 60) { 
                iconBoxSize -= 20;
                updateIconBoxSize();
            }
        });

        
        JPanel iconSizePanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 5));
        iconSizePanel.add(decreaseIconSizeButton);
        iconSizePanel.add(increaseIconSizeButton);

        leftPanel.add(iconSizePanel, BorderLayout.SOUTH);

        fileList.setFixedCellWidth(iconBoxSize);
        fileList.setFixedCellHeight(iconBoxSize);

        
        String[] sortOptions = {"A-Z", "Z-A", "Date Modified (Newest)", "Date Modified (Oldest)"};
        sortCombo = new JComboBox<>(sortOptions);
        sortCombo.setToolTipText("Sort files");

    
        sortCombo.addActionListener(e -> updateFileList());

        
        JPanel sortPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 5));
        sortPanel.add(new JLabel("Sort:"));
        sortPanel.add(sortCombo);

       
        leftPanel.add(sortPanel, BorderLayout.NORTH);

        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                int result = JOptionPane.showConfirmDialog(
                    frame,
                    "Are you sure you want to exit?",
                    "Confirm Exit",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.QUESTION_MESSAGE
                );
                if (result == JOptionPane.YES_OPTION) {
                   
                    frame.dispose();
                } 
            }
        });

       

        searchField.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    searchFiles(filterCombo.getSelectedItem().toString());
                } else if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    searchField.setText("");
                    updateFileList();
                }
            }
        });
    }

    private void saveFile() {
        File selected = fileList.getSelectedValue();
        if (selected == null || selected.isDirectory()) {
            statusLabel.setText("No file selected to save.");
            return;
        }
        JDialog progressDialog = showProgressDialog("Saving...");
        new Thread(() -> {
            boolean success = false;
            try (BufferedWriter writer = new BufferedWriter(new FileWriter(selected))) {
                writer.write(previewArea.getText());
                success = true;
            } catch (IOException ex) {
                SwingUtilities.invokeLater(() -> {
                    progressDialog.dispose();
                    JOptionPane.showMessageDialog(frame, "Failed to save file: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                });
            }
            if (success) {
                SwingUtilities.invokeLater(() -> {
                    progressDialog.dispose();
                    statusLabel.setText("File saved: " + selected.getName());
                });
            }
        }).start();
    }

    
    private void renameFile() {
        File selected = fileList.getSelectedValue();
        if (selected == null) {
            statusLabel.setText("No file selected to rename.");
            return;
        }
        String newName = JOptionPane.showInputDialog(frame, "Enter new name:", selected.getName());
        if (newName == null || newName.trim().isEmpty()) {
            statusLabel.setText("Rename cancelled or empty name.");
            return;
        }
        File renamedFile = new File(selected.getParentFile(), newName);
        if (renamedFile.exists()) {
            JOptionPane.showMessageDialog(frame, "A file or folder with that name already exists.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        boolean success = selected.renameTo(renamedFile);
        if (success) {
            statusLabel.setText("Renamed to: " + newName);
            updateFileList();
        } else {
            JOptionPane.showMessageDialog(frame, "Failed to rename file or folder.", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

   
    private void goBack() {
        if (!directoryHistory.isEmpty()) {
            File previousDirectory = directoryHistory.pop();
            if (previousDirectory != null && previousDirectory.exists() && previousDirectory.isDirectory()) {
                currentDirectory = previousDirectory;
                pathField.setText(currentDirectory.getAbsolutePath());
                updateFileList();
                
            } else {
                statusLabel.setText("No previous directory in history.");
            }
        } else {
            statusLabel.setText("No previous directory in history.");
        }
    }

    
    private void navigateToDirectory() {
        String path = pathField.getText().trim();
        if (path.isEmpty()) {
            statusLabel.setText("Path field is empty.");
            return;
        }
        File dir = new File(path);
        if (dir.exists() && dir.isDirectory()) {
            directoryHistory.push(currentDirectory);
            currentDirectory = dir;
            updateFileList();
            statusLabel.setText("Navigated to: " + dir.getAbsolutePath());
        } else {
            statusLabel.setText("Invalid directory: " + path);
        }
    }

    
    private void loadChildrenAsync(DefaultMutableTreeNode node) {
        new Thread(() -> {
            FileNode fn = (FileNode) node.getUserObject();
            File dir = fn.getFile();
            if (dir.isDirectory()) {
                File[] files = dir.listFiles(File::isDirectory);
                if (files != null) {
                    SwingUtilities.invokeLater(() -> {
                        node.removeAllChildren();
                        for (File file : files) {
                            DefaultMutableTreeNode childNode = new DefaultMutableTreeNode(new FileNode(file));
                            File[] subDirs = file.listFiles(File::isDirectory);
                            if (subDirs != null && subDirs.length > 0) {
                                childNode.add(new DefaultMutableTreeNode(Boolean.TRUE));
                            }
                            node.add(childNode);
                        }
                        treeModel.reload(node);
                    });
                }
            }
        }).start();
    }

   
    private void searchFiles(String filter) {
        listModel.clear();
        searchResultCount = 0;
        String searchText = searchField. getText().trim().toLowerCase();
        String pattern = filter.equals("All files") ? "" : filter.replace("*", "").toLowerCase();

      
        String scope = (String) searchScopeCombo.getSelectedItem();
        File[] roots;
        if ("Entire Drive".equals(scope)) {
            roots = File.listRoots();
        } else {
            roots = new File[]{currentDirectory};
        }
      

        JDialog progressDialog = showProgressDialog("Searching...");

        SwingWorker<Void, File> worker = new SwingWorker<>() {
            @Override
            protected Void doInBackground() {
                for (File root : roots) {
                    searchFilesRecursiveWorker(root, searchText, pattern);
                }
                return null;
            }

            private void searchFilesRecursiveWorker(File dir, String searchText, String pattern) {
                if (searchResultCount >= SEARCH_RESULT_LIMIT) return;
                File[] files = dir.listFiles();
                if (files == null) return;

             
                java.util.Arrays.stream(files).parallel().forEach(file -> {
                    if (searchResultCount >= SEARCH_RESULT_LIMIT) return;
                    String name = file.getName().toLowerCase();
                    boolean matchesText = searchText.isEmpty() || name.contains(searchText);
                    boolean matchesPattern = pattern.isEmpty() || name.endsWith(pattern);

                    
                    if (matchesText && matchesPattern) {
                        synchronized (listModel) {
                            if (searchResultCount < SEARCH_RESULT_LIMIT) {
                                publish(file);
                                searchResultCount++;
                            }
                        }
                    }
                    if (file.isDirectory()) {
                        searchFilesRecursiveWorker(file, searchText, pattern);
                    }
                });
            }

            @Override
            protected void process(List<File> chunks) {
                for (File file : chunks) {
                    listModel.addElement(file);
                }
            }

            @Override
            protected void done() {
                progressDialog.dispose();
                statusLabel.setText("Search complete. " + searchResultCount + " result(s) found.");
            }
        };
        worker.execute();
    }

    
    
    private void updateFileList() {
        if (listModel == null || currentDirectory == null) return;
        listModel.clear();
        new Thread(() -> {
            File[] files = currentDirectory.listFiles();
            if (files != null) {
                
                String selectedSort = (String) sortCombo.getSelectedItem();
                if ("A-Z".equals(selectedSort)) {
                    java.util.Arrays.sort(files, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
                } else if ("Z-A".equals(selectedSort)) {
                    java.util.Arrays.sort(files, (a, b) -> b.getName().compareToIgnoreCase(a.getName()));
                } else if ("Date Modified (Newest)".equals(selectedSort)) {
                    java.util.Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
                } else if ("Date Modified (Oldest)".equals(selectedSort)) {
                    java.util.Arrays.sort(files, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
                }
                SwingUtilities.invokeLater(() -> {
                    for (File file : files) {
                        listModel.addElement(file);
                    }
                });
            }
        }).start();
    }

   
    private void moveFile() {
        File selected = fileList.getSelectedValue();
        if (selected == null) {
            statusLabel.setText("No file or folder selected to move.");
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Select destination directory");
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setAcceptAllFileFilterUsed(false);
        int result = chooser.showOpenDialog(frame);
        if (result == JFileChooser.APPROVE_OPTION) {
            File destDir = chooser.getSelectedFile();
            if (!destDir.isDirectory()) {
                JOptionPane.showMessageDialog(frame, "Selected destination is not a directory.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            File destFile = new File(destDir, selected.getName());
            if (destFile.exists()) {
                JOptionPane.showMessageDialog(frame, "A file or folder with the same name already exists in the destination.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            JDialog progressDialog = showProgressDialog("Moving...");
            new Thread(() -> {
                final boolean[] success = new boolean[1];
                if (selected.isDirectory()) {
                    try {
                        copyDirectory(selected, destFile);
                        deleteDirectoryRecursively(selected);
                        success[0] = true;
                    } catch (IOException ex) {
                        success[0] = false;
                    }
                } else {
                    success[0] = selected.renameTo(destFile);
                    if (!success[0]) {
                        try {
                            copyFileBuffered(selected, destFile);
                            selected.delete();
                            success[0] = true;
                        } catch (IOException ex) {
                            success[0] = false;
                        }
                    }
                }
                SwingUtilities.invokeLater(() -> {
                    progressDialog.dispose();
                    if (success[0]) {
                        statusLabel.setText("Moved to: " + destDir.getAbsolutePath());
                        updateFileList();
                    } else {
                        JOptionPane.showMessageDialog(frame, "Failed to move file or folder.", "Error", JOptionPane.ERROR_MESSAGE);
                    }
                });
            }).start();
        }
    }

    // Example for deleteFile:
    private void deleteFile() {
        File selected = fileList.getSelectedValue();
        if (selected == null) {
            statusLabel.setText("No file selected to delete.");
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(frame, "Are you sure you want to delete: " + selected.getName() + "?", "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            JDialog progressDialog = showProgressDialog("Deleting...");
            new Thread(() -> {
                boolean success = false;
                try {
                    if (selected.isDirectory()) {
                        deleteDirectoryRecursively(selected);
                        success = true;
                    } else {
                        success = selected.delete();
                    }
                } catch (IOException ex) {
                    success = false;
                }
                boolean finalSuccess = success;
                SwingUtilities.invokeLater(() -> {
                    progressDialog.dispose();
                    if (finalSuccess) {
                        statusLabel.setText("Deleted: " + selected.getName());
                        updateFileList();
                    } else {
                        JOptionPane.showMessageDialog(frame, "Failed to delete: " + selected.getName(), "Error", JOptionPane.ERROR_MESSAGE);
                    }
                });
            }).start();
        }
    }

  
    private void createFile() {
        String fileName = JOptionPane.showInputDialog(frame, "Enter new file name:");
        if (fileName == null || fileName.trim().isEmpty()) {
            statusLabel.setText("File creation cancelled or empty name.");
            return;
        }
        File newFile = new File(currentDirectory, fileName);
        if (newFile.exists()) {
            JOptionPane.showMessageDialog(frame, "File already exists.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        try {
            if (newFile.createNewFile()) {
                statusLabel.setText("File created: " + newFile.getName());
                updateFileList();
            } else {
                throw new IOException("Failed to create file.");
            }
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(frame, "Failed to create file: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

  
    private void createFolder() {
        String folderName = JOptionPane.showInputDialog(frame, "Enter new folder name:");
        if (folderName == null || folderName.trim().isEmpty()) {
            statusLabel.setText("Folder creation cancelled or empty name.");
            return;
        }
        File newFolder = new File(currentDirectory, folderName);
        if (newFolder.exists()) {
            JOptionPane.showMessageDialog(frame, "Folder already exists.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (newFolder.mkdir()) {
            statusLabel.setText("Folder created: " + newFolder.getName());
            updateFileList();
        } else {
            JOptionPane.showMessageDialog(frame, "Failed to create folder.", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

  
    private void openFile() {
        File selected = fileList.getSelectedValue();
        if (selected == null) {
            statusLabel.setText("No file selected to open.");
            return;
        }
        if (selected.isDirectory()) {
            directoryHistory.push(currentDirectory);
            currentDirectory = selected;
            pathField.setText(currentDirectory.getAbsolutePath());
            updateFileList();
          
        } else {
            JDialog progressDialog = showProgressDialog("Opening file...");
            new Thread(() -> {
                try {
                    Desktop.getDesktop().open(selected);
                    SwingUtilities.invokeLater(() -> {
                        progressDialog.dispose();
                        statusLabel.setText("Opened: " + selected.getName());
                    });
                } catch (IOException ex) {
                    SwingUtilities.invokeLater(() -> {
                        progressDialog.dispose();
                        JOptionPane.showMessageDialog(frame, "Failed to open file: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                    });
                }
            }).start();
        }
    }

  
    private void showDetails() {
        File selected = fileList.getSelectedValue();
        if (selected == null) {
            JOptionPane.showMessageDialog(frame, "No file or folder selected.", "Details", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Name: ").append(selected.getName().isEmpty() ? selected.getAbsolutePath() : selected.getName()).append("\n");
        sb.append("Path: ").append(selected.getAbsolutePath()).append("\n");
        sb.append("Type: ").append(selected.isDirectory() ? "Directory" : "File").append("\n");
        sb.append("Size: ").append(selected.isDirectory() ? "-" : humanReadableByteCount(selected.length())).append("\n");
        sb.append("Last Modified: ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(selected.lastModified())).append("\n");
        sb.append("Readable: ").append(selected.canRead()).append("\n");
        sb.append("Writable: ").append(selected.canWrite()).append("\n");
        sb.append("Executable: ").append(selected.canExecute()).append("\n");
        JOptionPane.showMessageDialog(frame, sb.toString(), "Details", JOptionPane.INFORMATION_MESSAGE);
    }


    private static String humanReadableByteCount(long bytes) {
        if (bytes < 1024) return bytes + " B";
        int exp = (int) (Math.log(bytes) / Math.log(1024));
        char pre = "KMGTPE".charAt(exp-1) ;
        return String.format("%.2f %sB", bytes / Math.pow(1024, exp), pre);
    }

   
    private void loadFileContentAsync(File file) {
        final int MAX_LINES = 1000; 
        final int MAX_CHARS = 500_000; 
        previewArea.setText("Loading...");
        previewArea.setEditable(false);
        new Thread(() -> {
            StringBuilder content = new StringBuilder();
            int lines = 0;
            int chars = 0;
            boolean truncated = false;
            try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (lines >= MAX_LINES || chars + line.length() > MAX_CHARS) {
                        truncated = true;
                        break;
                    }
                    content.append(line).append("\n");
                    lines++;
                    chars += line.length();
                }
                final boolean isTruncated = truncated;
                SwingUtilities.invokeLater(() -> {
                    previewArea.setText(content.toString() + (isTruncated ? "\n\n[Preview truncated. File is too large to display completely.]" : ""));
                    previewArea.setEditable(true);
                });
            } catch (IOException ex) {
                SwingUtilities.invokeLater(() -> {
                    previewArea.setText("Unable to load file: " + ex.getMessage());
                    previewArea.setEditable(false);
                });
            }
        }).start();
    }


    private void displayMetadata(File file) {
        if (file == null) {

            return;
        }
        StringBuilder sb = new StringBuilder("<html>");
        sb.append("<b>Name:</b> ").append(file.getName().isEmpty() ? file.getAbsolutePath() : file.getName()).append("<br>");
        sb.append("<b>Path:</b> ").append(file.getAbsolutePath()).append("<br>");
        sb.append("<b>Type:</b> ").append(file.isDirectory() ? "Directory" : "File").append("<br>");
        sb.append("<b>Size:</b> ").append(file.isDirectory() ? "-" : file.length() + " bytes").append("<br>");
        sb.append("<b>Last Modified:</b> ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(file.lastModified())).append("<br>");
        sb.append("<b>Readable:</b> ").append(file.canRead()).append("<br>");
        sb.append("<b>Writable:</b> ").append(file.canWrite()).append("<br>");
        sb.append("<b>Executable:</b> ").append(file.canExecute()).append("<br>");
        sb.append("</html>");
       
    }

    
    private void refreshTreeAndList() {
        
        updateFileList();
        
        TreePath selectionPath = directoryTree.getSelectionPath();
        DefaultMutableTreeNode root = (DefaultMutableTreeNode) treeModel.getRoot();
        root.removeAllChildren();
        loadChildrenAsync(root);
        treeModel.reload();
        if (selectionPath != null) {
            directoryTree.setSelectionPath(selectionPath);
        }
        statusLabel.setText("Refreshed.");
    }


    private JDialog showProgressDialog(String message) {
        JDialog dialog = new JDialog(frame, "Please Wait", false);
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 20, 10, 20));
        JLabel label = new JLabel(message);
        JProgressBar bar = new JProgressBar();
        bar.setIndeterminate(true);
        panel.add(label, BorderLayout.NORTH);
        panel.add(bar, BorderLayout.CENTER);
        dialog.getContentPane().add(panel);
        dialog.pack();
        dialog.setLocationRelativeTo(frame);
        dialog.setVisible(true);
        return dialog;
    }


  
    private static class FileNode {
        private final File file;

        public FileNode(File file) {
            this.file = file;
        }

        public File getFile() {
            return file;
        }

        @Override
        public String toString() {
            return file.getName().isEmpty() ? file.getAbsolutePath() : file.getName();
        }
    }

  
    private static class FileTreeCellRenderer extends DefaultTreeCellRenderer {
        @Override
        public Component getTreeCellRendererComponent(JTree tree, Object value, boolean sel, boolean expanded, boolean leaf, int row, boolean hasFocus) {
            super.getTreeCellRendererComponent(tree, value, sel, expanded, leaf, row, hasFocus);
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) value;
            Object userObject = node.getUserObject();
            if (userObject instanceof FileNode) {
                File file = ((FileNode) userObject).getFile();
                setText(file.getName().isEmpty() ? file.getAbsolutePath() : file.getName());
                setIcon(FileSystemView.getFileSystemView().getSystemIcon(file));
            }
            return this;
        }
    }


    private static class FileListCellRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
            super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            if (value instanceof File) {
                File file = (File) value;
                setText("<html><center>" + (file.getName().isEmpty() ? file.getAbsolutePath() : file.getName()) + "</center></html>");
                setIcon(FileSystemView.getFileSystemView().getSystemIcon(file));
                setHorizontalTextPosition(CENTER);
                setVerticalTextPosition(BOTTOM);
                setHorizontalAlignment(CENTER);
                setVerticalAlignment(CENTER);
                setBorder(BorderFactory.createLineBorder(isSelected ? Color.BLUE : Color.LIGHT_GRAY, isSelected ? 2 : 1));
                setBackground(isSelected ? new Color(184, 207, 229) : Color.WHITE);
                setOpaque(true);
            }
            return this;
        }
    }


   
   
    private static class FileTransferable implements java.awt.datatransfer.Transferable {
        private final File file;
        public FileTransferable(File file) {
            this.file = file;
        }
        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[]{DataFlavor.javaFileListFlavor};
        }
        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return flavor.equals(DataFlavor.javaFileListFlavor);
        }
        @Override
        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
            if (!isDataFlavorSupported(flavor)) {
                throw new UnsupportedFlavorException(flavor);
            }
            return java.util.Collections.singletonList(file);
        }
    }


    private JPopupMenu createFileListPopupMenu() {
        JPopupMenu popup = new JPopupMenu();

        JMenuItem openItem = new JMenuItem("Open");
        JMenuItem deleteItem = new JMenuItem("Delete");
        JMenuItem renameItem = new JMenuItem("Rename");
        JMenuItem detailsItem = new JMenuItem("Details");
        JMenuItem moveItem = new JMenuItem("Move");

        openItem.addActionListener(e -> openFile());
        deleteItem.addActionListener(e -> deleteFile());
        renameItem.addActionListener(e -> renameFile());
        detailsItem.addActionListener(e -> showDetails());
        moveItem.addActionListener(e -> moveFile());

        popup.add(openItem);
        popup.add(deleteItem);
        popup.add(renameItem);
        popup.add(detailsItem);
        popup.add(moveItem);

        popup.addSeparator();

        JMenuItem copyItem = new JMenuItem("Copy");
        JMenuItem pasteItem = new JMenuItem("Paste Here");

        copyItem.addActionListener(e -> {
            File selected = fileList.getSelectedValue();
            if (selected != null) {
                clipboardFile = selected;
                clipboardIsMove = false;
                statusLabel.setText("Ready to copy: " + selected.getName());
            }
        });

        pasteItem.addActionListener(e -> {
            if (clipboardFile == null) {
                statusLabel.setText("Nothing to paste.");
                return;
            }
          
            File dest = new File(currentDirectory, clipboardFile.getName());
            if (dest.exists()) {
                String baseName = clipboardFile.getName();
                String name = baseName;
                String ext = "";
                int dot = baseName.lastIndexOf('.');
                if (clipboardFile.isFile() && dot > 0) {
                    name = baseName.substring(0, dot);
                    ext = baseName.substring(dot);
                }
                int copyIndex = 1;
                File tryFile;
                do {
                    String newName = clipboardFile.isFile()
                        ? String.format("%s(%d)%s", name, copyIndex, ext)
                        : String.format("%s(%d)", name, copyIndex);
                    tryFile = new File(currentDirectory, newName);
                    copyIndex++;
                } while (tryFile.exists());
                dest = tryFile;
            }
            JDialog progressDialog = showProgressDialog(clipboardIsMove ? "Moving..." : "Copying...");
            File finalDest = dest;
            new Thread(() -> {
                try {
                    if (clipboardFile.isDirectory()) {
                        copyDirectory(clipboardFile, finalDest);
                        if (clipboardIsMove) deleteDirectoryRecursively(clipboardFile);
                    } else {
                        copyFileBuffered(clipboardFile, finalDest);
                        if (clipboardIsMove) clipboardFile.delete();
                    }
                    SwingUtilities.invokeLater(() -> {
                        progressDialog.dispose();
                        updateFileList();
                        statusLabel.setText((clipboardIsMove ? "Moved: " : "Copied: ") + finalDest.getName());
                        clipboardFile = null;
                        clipboardIsMove = false;
                    });
                } catch (IOException ex) {
                    SwingUtilities.invokeLater(() -> {
                        progressDialog.dispose();
                        JOptionPane.showMessageDialog(frame, "Paste failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                    });
                }
            }).start();
        });

        popup.add(copyItem);
        popup.add(pasteItem);

        return popup;
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}
        SwingUtilities.invokeLater(FileManager::new);
    }

    // method class:
    private void updateIconBoxSize() {
        fileList.setFixedCellWidth(iconBoxSize);
        fileList.setFixedCellHeight(iconBoxSize);
        fileList.repaint();
    }
}
