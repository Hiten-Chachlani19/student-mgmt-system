import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.sql.*;
import java.util.Arrays;
import java.util.Vector;
import java.util.regex.PatternSyntaxException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public class StudentDashboard extends JFrame {

    // --- Database Configuration (MySQL) ---
    private static final String DB_NAME = "student_management_db";
    private static final String DB_HOST = "localhost:3306";
    // *** IMPORTANT: CHANGE THESE CREDENTIALS TO MATCH YOUR MYSQL SERVER ***
    private static final String DB_USER = "root"; 
    private static final String DB_PASSWORD = ""; 
    
    // URL for connecting to the server root (used for creating the DB) - Simplified for local use
    private static final String ROOT_URL = "jdbc:mysql://" + DB_HOST + "/?serverTimezone=UTC";
    // URL for connecting to the specific database - Simplified for local use
    private static final String DB_URL = "jdbc:mysql://" + DB_HOST + "/" + DB_NAME + "?serverTimezone=UTC";
    private static final String TABLE_NAME = "students";

    private JTable studentTable;
    private DefaultTableModel tableModel;
    private TableRowSorter<DefaultTableModel> sorter;

    // UI Components
    private JComboBox<String> collegeFilterComboBox;
    private JTextField searchField, firstNameField, lastNameField;
    private JComboBox<String> collegeRegisterComboBox;
    private JLabel studentCollegeLabel, lastEnrolledLabel, totalCreditsLabel;
    private JProgressBar creditsProgressBar;
    private JLabel iconLabel;

    private final String[] columnNames = {"ID", "First Name", "Last Name", "College", "Enrolled Date", "Credits"};
    private final String[] colleges = {"All Colleges", "Engineering", "Education", "Health Professions", "Business", "Arts and Sciences"};
    
    // Initial data for first-time database creation
    private final String[][] initialData = {
        {"Harshita", "Laichandani", "Engineering", LocalDate.now().plusDays(3).format(DateTimeFormatter.ISO_DATE), "0"},
        {"Kunal", "Ojha", "Education", "N/A", "0"},
        {"Zahid", "Dravid", "Business", "N/A", "0"},
        {"Aditi", "Estwar", "Business", "N/A", "0"},
        {"Umesh", "Zaki", "Arts and Sciences", "N/A", "0"},
    };

    public StudentDashboard() {
        // --- 1. Database Initialization ---
        try {
            // Load the MySQL JDBC driver
            Class.forName("com.mysql.cj.jdbc.Driver");
            initDatabaseAndTable(); // New combined method for MySQL
        } catch (ClassNotFoundException e) {
            JOptionPane.showMessageDialog(null, 
                "MySQL JDBC Driver (Connector/J) not found. Please add the library to your classpath.", 
                "Driver Error", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        } catch (SQLException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(null, 
                "Database error. Check your MySQL server status and credentials (DB_USER/DB_PASSWORD): " + e.getMessage(), 
                "DB Error", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }

        // --- 2. Frame Setup ---
        setTitle("uni_app | Student Management Dashboard (MySQL)");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());
        setPreferredSize(new Dimension(1000, 650));
        
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        splitPane.setResizeWeight(0.25); 

        JPanel leftPanel = createLeftPanel();
        splitPane.setLeftComponent(leftPanel);

        JPanel rightPanel = createRightPanel();
        splitPane.setRightComponent(rightPanel);

        add(splitPane, BorderLayout.CENTER);
        pack();
        setLocationRelativeTo(null); 
        setVisible(true);
        
        // Load data into the table and select the first row
        loadStudentsFromDb();
    }

    // ====================================================================
    // Database Management Methods
    // ====================================================================

    /**
     * Establishes connection to the target MySQL database.
     */
    private Connection connect() throws SQLException {
        return DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
    }
    
    /**
     * Establishes connection to the MySQL server root (for creating the DB).
     */
    private Connection connectRoot() throws SQLException {
        return DriverManager.getConnection(ROOT_URL, DB_USER, DB_PASSWORD);
    }

    /**
     * Creates the database and the students table if they do not exist.
     */
    private void initDatabaseAndTable() throws SQLException {
        // Step 1: Connect to server root and create the database
        try (Connection rootConn = connectRoot(); 
             Statement stmt = rootConn.createStatement()) {
            
            String createDbSql = "CREATE DATABASE IF NOT EXISTS " + DB_NAME;
            stmt.executeUpdate(createDbSql);
        }
        
        // Step 2: Connect to the newly created/existing database and create the table
        try (Connection conn = connect(); 
             Statement stmt = conn.createStatement()) {
            
            // SQL statement for creating a new table (using MySQL's AUTO_INCREMENT)
            String createTableSql = "CREATE TABLE IF NOT EXISTS " + TABLE_NAME + " (\n"
                + " id INT PRIMARY KEY AUTO_INCREMENT,\n"
                + " first_name VARCHAR(100) NOT NULL,\n"
                + " last_name VARCHAR(100) NOT NULL,\n"
                + " college VARCHAR(100) NOT NULL,\n"
                + " enrolled_date VARCHAR(20),\n"
                + " credits INT DEFAULT 0\n"
                + ");";

            stmt.executeUpdate(createTableSql);

            // Step 3: Check if table is empty and populate with initial data if so
            try (ResultSet rs = stmt.executeQuery("SELECT COUNT(*) AS count FROM " + TABLE_NAME)) {
                if (rs.next() && rs.getInt("count") == 0) {
                    insertInitialData(conn);
                }
            }
        }
    }
    
    /**
     * Populates the database with initial student data.
     */
    private void insertInitialData(Connection conn) throws SQLException {
        String insertSql = "INSERT INTO " + TABLE_NAME + " (first_name, last_name, college, enrolled_date, credits) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement pstmt = conn.prepareStatement(insertSql)) {
            for (String[] data : initialData) {
                pstmt.setString(1, data[0]);
                pstmt.setString(2, data[1]);
                pstmt.setString(3, data[2]);
                pstmt.setString(4, data[3]);
                pstmt.setInt(5, Integer.parseInt(data[4]));
                pstmt.addBatch();
            }
            pstmt.executeBatch();
            System.out.println("Initial data inserted into MySQL.");
        }
    }

    /**
     * Loads student data from the MySQL database into the JTable.
     */
    private void loadStudentsFromDb() {
        // Clear existing data
        tableModel.setRowCount(0);
        
        String selectSql = "SELECT * FROM " + TABLE_NAME + " ORDER BY id DESC";
        
        try (Connection conn = connect();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(selectSql)) {
            
            while (rs.next()) {
                Vector<String> row = new Vector<>();
                row.add(String.valueOf(rs.getInt("id")));
                row.add(rs.getString("first_name"));
                row.add(rs.getString("last_name"));
                row.add(rs.getString("college"));
                row.add(rs.getString("enrolled_date"));
                row.add(String.valueOf(rs.getInt("credits")));
                tableModel.addRow(row);
            }
            
            // Select the first row loaded (if any)
            if (tableModel.getRowCount() > 0) {
                studentTable.getSelectionModel().setSelectionInterval(0, 0);
                handleViewDetails(0);
            }

        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Failed to load data: " + e.getMessage(), "DB Load Error", JOptionPane.ERROR_MESSAGE);
            e.printStackTrace();
        }
    }


    // ====================================================================
    // UI Creation Methods (Unchanged)
    // ====================================================================

    private JPanel createLeftPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        
        // --- Search/Filter Section ---
        JCheckBox searchCheck = new JCheckBox("Search Student (Name/ID):");
        searchCheck.setAlignmentX(Component.LEFT_ALIGNMENT);
        searchCheck.setSelected(true); 
        panel.add(searchCheck);
        
        searchField = new JTextField(15);
        searchField.setMaximumSize(new Dimension(Integer.MAX_VALUE, searchField.getPreferredSize().height));
        searchField.addKeyListener(new KeyAdapter() {
            public void keyReleased(KeyEvent e) {
                filterTable();
            }
        });
        panel.add(searchField);
        panel.add(Box.createVerticalStrut(10));

        JCheckBox filterCheck = new JCheckBox("Filter by College:");
        filterCheck.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(filterCheck);

        collegeFilterComboBox = new JComboBox<>(colleges);
        collegeFilterComboBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, collegeFilterComboBox.getPreferredSize().height));
        collegeFilterComboBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        collegeFilterComboBox.addActionListener(e -> filterTable());
        panel.add(collegeFilterComboBox);
        panel.add(Box.createVerticalStrut(20));

        // --- Student Profile Details Section ---
        JLabel profileHeader = new JLabel("<html><b><font size='+1'>Student Profile Details</font></b></html>");
        profileHeader.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(profileHeader);
        panel.add(Box.createVerticalStrut(10));
        
        // Profile Info Panel (Image, Progress Bar)
        JPanel profileInfoPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        profileInfoPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        
        // Left part: 'ZD' icon
        iconLabel = new JLabel("ZD");
        iconLabel.setFont(new Font("SansSerif", Font.BOLD, 30));
        iconLabel.setForeground(Color.WHITE);
        iconLabel.setBackground(new Color(50, 150, 250)); 
        iconLabel.setOpaque(true);
        iconLabel.setPreferredSize(new Dimension(50, 50));
        iconLabel.setHorizontalAlignment(SwingConstants.CENTER);
        iconLabel.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        
        profileInfoPanel.add(iconLabel);
        
        // Right part: Progress Bar
        JPanel progressPanel = new JPanel();
        progressPanel.setLayout(new BoxLayout(progressPanel, BoxLayout.Y_AXIS));
        
        creditsProgressBar = new JProgressBar(0, 120);
        creditsProgressBar.setValue(0);
        creditsProgressBar.setString("0% (0/120)");
        creditsProgressBar.setStringPainted(true);
        creditsProgressBar.setPreferredSize(new Dimension(50, 50)); 
        creditsProgressBar.setOrientation(SwingConstants.VERTICAL);
        creditsProgressBar.setForeground(new Color(0, 150, 0)); 
        creditsProgressBar.setBackground(new Color(240, 240, 240));

        progressPanel.add(creditsProgressBar);
        profileInfoPanel.add(progressPanel);

        panel.add(profileInfoPanel);
        panel.add(Box.createVerticalStrut(10));

        // Detailed Profile Text
        studentCollegeLabel = new JLabel("College: Business");
        lastEnrolledLabel = new JLabel("Last Enrolled: N/A");
        totalCreditsLabel = new JLabel("Total Credits: 0 (of 120)");
        
        studentCollegeLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        lastEnrolledLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        totalCreditsLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        
        panel.add(studentCollegeLabel);
        panel.add(lastEnrolledLabel);
        panel.add(totalCreditsLabel);
        panel.add(Box.createVerticalGlue()); 

        // --- Add New Student Section ---
        JCheckBox addCheck = new JCheckBox("Add New Student");
        addCheck.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(addCheck);
        panel.add(Box.createVerticalStrut(10));

        // Form fields for adding new student
        panel.add(createFormField("First Name:", firstNameField = new JTextField(15)));
        panel.add(createFormField("Last Name:", lastNameField = new JTextField(15)));

        JPanel collegePanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        collegePanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        collegePanel.add(new JLabel("College:"));
        
        Vector<String> regColleges = new Vector<>();
        for (int i = 1; i < colleges.length; i++) {
            regColleges.add(colleges[i]);
        }
        collegeRegisterComboBox = new JComboBox<>(regColleges);
        collegeRegisterComboBox.setSelectedItem("Engineering"); 
        collegePanel.add(collegeRegisterComboBox);
        panel.add(collegePanel);
        panel.add(Box.createVerticalStrut(15));
        
        // Register Student Button (CRUD: Create)
        JButton registerButton = new JButton("Register Student");
        registerButton.setBackground(new Color(144, 238, 144)); 
        registerButton.setOpaque(true);
        registerButton.setBorderPainted(false);
        registerButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        registerButton.addActionListener(e -> handleRegisterStudent());
        
        panel.add(registerButton);

        return panel;
    }

    private JPanel createFormField(String label, JTextField field) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(new JLabel(label));
        field.setColumns(8);
        panel.add(field);
        return panel;
    }

    private JPanel createRightPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(15, 10, 15, 15));

        // --- Table Setup ---
        Vector<String> columnV = new Vector<>(Arrays.asList(columnNames));

        tableModel = new DefaultTableModel(new Vector<>(), columnV) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false; 
            }
        };
        studentTable = new JTable(tableModel);
        
        sorter = new TableRowSorter<>(tableModel);
        studentTable.setRowSorter(sorter);

        // Add a listener to populate the left panel when a row is clicked (CRUD: Read)
        studentTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && studentTable.getSelectedRow() != -1) {
                handleViewDetails(studentTable.getSelectedRow());
            }
        });
        
        JScrollPane scrollPane = new JScrollPane(studentTable);
        panel.add(scrollPane, BorderLayout.CENTER);
        
        // --- CRUD Buttons Panel ---
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));

        JButton updateButton = new JButton("Update Student");
        updateButton.addActionListener(e -> handleUpdateStudent());
        
        JButton deleteButton = new JButton("Delete Student");
        deleteButton.addActionListener(e -> handleDeleteStudent());
        
        JButton refreshButton = new JButton("Refresh/Clear Filter"); 
        refreshButton.addActionListener(e -> {
            sorter.setRowFilter(null);
            collegeFilterComboBox.setSelectedIndex(0);
            searchField.setText("");
            loadStudentsFromDb(); // Reload data from DB on manual refresh
        });

        buttonPanel.add(updateButton);
        buttonPanel.add(deleteButton);
        buttonPanel.add(refreshButton);

        panel.add(buttonPanel, BorderLayout.SOUTH);

        return panel;
    }

    // ====================================================================
    // Logic Methods (Filter, Search, CRUD - DB Operations)
    // ====================================================================

    /**
     * Applies filtering based on the college combo box and the search text field.
     */
    private void filterTable() {
        RowFilter<DefaultTableModel, Object> filter = null;
        String college = (String) collegeFilterComboBox.getSelectedItem();
        String searchText = searchField.getText().trim();
        
        // 1. College Filter (Column 3)
        RowFilter<DefaultTableModel, Object> collegeFilter = null;
        if (!college.equals("All Colleges")) {
            // Filter by exact college name in column 3
            collegeFilter = RowFilter.regexFilter(college, 3);
        }

        // 2. Search Filter (Across columns 0, 1, 2) - ID, First Name, Last Name
        RowFilter<DefaultTableModel, Object> searchFilter = null;
        if (!searchText.isEmpty()) {
            try {
                // Combine search on ID (0), First Name (1), Last Name (2)
                String pattern = "(?i)" + searchText;
                searchFilter = RowFilter.regexFilter(pattern, 0, 1, 2);
            } catch (PatternSyntaxException e) {
                return;
            }
        }

        // Combine filters: Must pass BOTH college and search criteria
        if (collegeFilter != null && searchFilter != null) {
            filter = RowFilter.andFilter(Arrays.asList(collegeFilter, searchFilter));
        } else if (collegeFilter != null) {
            filter = collegeFilter;
        } else if (searchFilter != null) {
            filter = searchFilter;
        }

        sorter.setRowFilter(filter);
    }

    /**
     * Handles the 'Register Student' (CRUD: Create) operation.
     */
    private void handleRegisterStudent() {
        String fName = firstNameField.getText().trim();
        String lName = lastNameField.getText().trim();
        String college = (String) collegeRegisterComboBox.getSelectedItem();

        if (fName.isEmpty() || lName.isEmpty() || college == null) {
            JOptionPane.showMessageDialog(this, "Please complete all fields.", "Input Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        
        String insertSql = "INSERT INTO " + TABLE_NAME + " (first_name, last_name, college, enrolled_date, credits) VALUES (?, ?, ?, ?, ?)";
        
        try (Connection conn = connect();
             PreparedStatement pstmt = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
            
            pstmt.setString(1, fName);
            pstmt.setString(2, lName);
            pstmt.setString(3, college);
            pstmt.setString(4, "N/A"); // Default enrollment date
            pstmt.setInt(5, 0);       // Default credits
            
            int affectedRows = pstmt.executeUpdate();
            
            if (affectedRows > 0) {
                JOptionPane.showMessageDialog(this, fName + " " + lName + " registered successfully!", "Success (CRUD: Create)", JOptionPane.INFORMATION_MESSAGE);
                loadStudentsFromDb(); // Reload table data from DB
                
                // Clear the form fields
                firstNameField.setText("");
                lastNameField.setText("");
            }

        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Registration failed: " + e.getMessage(), "DB Error", JOptionPane.ERROR_MESSAGE);
            e.printStackTrace();
        }
    }
    
    /**
     * Handles populating the left panel (CRUD: Read) based on the selected row.
     */
    private void handleViewDetails(int viewRowIndex) {
        if (viewRowIndex == -1 || viewRowIndex >= studentTable.getRowCount()) {
            // Clear details if no row is selected
            iconLabel.setText("N/A");
            studentCollegeLabel.setText("College: N/A");
            lastEnrolledLabel.setText("Last Enrolled: N/A");
            totalCreditsLabel.setText("Total Credits: 0 (of 120)");
            creditsProgressBar.setValue(0);
            creditsProgressBar.setString("0% (0/120)");
            return;
        }
        
        // Convert view index to model index (important for correct data access when filtered/sorted)
        int modelRow = studentTable.convertRowIndexToModel(viewRowIndex);

        // Get data from the model
        String fName = (String) tableModel.getValueAt(modelRow, 1);
        String lName = (String) tableModel.getValueAt(modelRow, 2);
        String college = (String) tableModel.getValueAt(modelRow, 3);
        String enrolledDate = (String) tableModel.getValueAt(modelRow, 4);
        int credits;
        try {
            credits = Integer.parseInt((String) tableModel.getValueAt(modelRow, 5));
        } catch (NumberFormatException e) {
            credits = 0;
        }
        
        // --- Update UI ---
        String initials = (fName.isEmpty() ? "" : fName.substring(0, 1)) + (lName.isEmpty() ? "" : lName.substring(0, 1));
        iconLabel.setText(initials.toUpperCase());
        
        studentCollegeLabel.setText("College: " + college);
        lastEnrolledLabel.setText("Last Enrolled: " + enrolledDate);
        totalCreditsLabel.setText("Total Credits: " + credits + " (of 120)");
        
        creditsProgressBar.setValue(credits);
        double percent = (credits / 120.0) * 100;
        creditsProgressBar.setString(String.format("%.0f%% (%d/120)", percent, credits));
    }
    
    /**
     * Handles the 'Update Student' (CRUD: Update) operation.
     */
    private void handleUpdateStudent() {
        int viewRow = studentTable.getSelectedRow();
        if (viewRow == -1) {
            JOptionPane.showMessageDialog(this, "Please select a student to update.", "Selection Error", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        int modelRow = studentTable.convertRowIndexToModel(viewRow);
        int studentId = Integer.parseInt((String) tableModel.getValueAt(modelRow, 0));
        String currentFName = (String) tableModel.getValueAt(modelRow, 1);
        String currentLName = (String) tableModel.getValueAt(modelRow, 2);

        // Prompt user for new credits
        String creditsStr = JOptionPane.showInputDialog(this, 
            "Update Credits for " + currentFName + " " + currentLName + " (0-120):", "Update Credits", JOptionPane.QUESTION_MESSAGE);
        
        if (creditsStr == null) return; // Cancelled

        int newCredits;
        try {
            newCredits = Integer.parseInt(creditsStr.trim());
            if (newCredits < 0 || newCredits > 120) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Invalid credit value (must be 0-120). Update cancelled.", "Input Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        String updateSql = "UPDATE " + TABLE_NAME + " SET credits = ? WHERE id = ?";
        
        try (Connection conn = connect();
             PreparedStatement pstmt = conn.prepareStatement(updateSql)) {
            
            pstmt.setInt(1, newCredits);
            pstmt.setInt(2, studentId);
            
            int affectedRows = pstmt.executeUpdate();
            
            if (affectedRows > 0) {
                JOptionPane.showMessageDialog(this, currentFName + " " + currentLName + "'s credits updated to " + newCredits + ".", "Update Success (CRUD: Update)", JOptionPane.INFORMATION_MESSAGE);
                loadStudentsFromDb(); // Reload table data from DB
            }

        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Update failed: " + e.getMessage(), "DB Error", JOptionPane.ERROR_MESSAGE);
            e.printStackTrace();
        }
    }
    
    /**
     * Handles the 'Delete Student' (CRUD: Delete) operation.
     */
    private void handleDeleteStudent() {
        int viewRow = studentTable.getSelectedRow();
        if (viewRow == -1) {
            JOptionPane.showMessageDialog(this, "Please select a student to delete.", "Selection Error", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        int modelRow = studentTable.convertRowIndexToModel(viewRow);
        int studentId = Integer.parseInt((String) tableModel.getValueAt(modelRow, 0));
        String fName = (String) tableModel.getValueAt(modelRow, 1);
        String lName = (String) tableModel.getValueAt(modelRow, 2);

        int confirm = JOptionPane.showConfirmDialog(this, 
            "Are you sure you want to delete " + fName + " " + lName + "? This action is permanent.", 
            "Confirm Delete (CRUD: Delete)", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        
        if (confirm == JOptionPane.YES_OPTION) {
            String deleteSql = "DELETE FROM " + TABLE_NAME + " WHERE id = ?";
            
            try (Connection conn = connect();
                 PreparedStatement pstmt = conn.prepareStatement(deleteSql)) {
                
                pstmt.setInt(1, studentId);
                int affectedRows = pstmt.executeUpdate();
                
                if (affectedRows > 0) {
                    JOptionPane.showMessageDialog(this, fName + " " + lName + " deleted successfully.", "Deletion Success", JOptionPane.INFORMATION_MESSAGE);
                    loadStudentsFromDb(); // Reload table data from DB
                }

            } catch (SQLException e) {
                JOptionPane.showMessageDialog(this, "Deletion failed: " + e.getMessage(), "DB Error", JOptionPane.ERROR_MESSAGE);
                e.printStackTrace();
            }
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(StudentDashboard::new);
    }
}
