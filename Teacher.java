import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import java.net.*;
import java.io.*;
import java.util.List;
import java.util.ArrayList;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;

public class Teacher {
    private JFrame frame;
    private JButton stopButton, viewStudentsButton, lockStudentsButton, unlockStudentsButton;
    private JButton startShareButton, stopShareButton;
    private JDesktopPane desktop;
    private ServerSocket serverSocket;
    private List<StudentHandler> students = new ArrayList<>();
    private ScreenBroadcaster screenBroadcaster;

    public static void main(String[] args) {
        String port = JOptionPane.showInputDialog("Enter Teacher's port:");
        new Teacher().initialize(Integer.parseInt(port));
    }

    public void initialize(int port) {
        try {
            serverSocket = new ServerSocket(port);
            setupGUI();
            while (true) {
                Socket studentSocket = serverSocket.accept();
                StudentHandler student = new StudentHandler(studentSocket, desktop, students);
                students.add(student);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void setupGUI() {
        frame = new JFrame("Teacher Dashboard");
        frame.setLayout(new BorderLayout());
        desktop = new JDesktopPane();
        desktop.setBackground(new Color(240, 240, 240));

        JPanel topPanel = new JPanel();
        topPanel.setBackground(new Color(50, 150, 250));
        JLabel titleLabel = new JLabel("Teacher Dashboard | Connected Students", SwingConstants.CENTER);
        titleLabel.setFont(new Font("Arial", Font.BOLD, 22));
        titleLabel.setForeground(Color.WHITE);
        topPanel.add(titleLabel);

        JPanel buttonPanel = new JPanel();
        stopButton = new JButton("Stop Server");
        viewStudentsButton = new JButton("View Students");
        lockStudentsButton = new JButton("Lock Students");
        unlockStudentsButton = new JButton("Unlock Students");
        startShareButton = new JButton("Start Screen Sharing");
        stopShareButton = new JButton("Stop Screen Sharing");
        stopShareButton.setEnabled(false);

        buttonPanel.add(viewStudentsButton);
        buttonPanel.add(lockStudentsButton);
        buttonPanel.add(unlockStudentsButton);
        buttonPanel.add(startShareButton);
        buttonPanel.add(stopShareButton);
        buttonPanel.add(stopButton);

        frame.add(topPanel, BorderLayout.NORTH);
        frame.add(buttonPanel, BorderLayout.SOUTH);
        frame.add(desktop, BorderLayout.CENTER);
        frame.setSize(800, 600);
        frame.setLocationRelativeTo(null);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setVisible(true);

        stopButton.addActionListener(e -> System.exit(0));
        viewStudentsButton.addActionListener(e -> showConnectedStudents());
        lockStudentsButton.addActionListener(e -> lockAllStudents());
        unlockStudentsButton.addActionListener(e -> unlockAllStudents());
        startShareButton.addActionListener(e -> startScreenSharing());
        stopShareButton.addActionListener(e -> stopScreenSharing());
    }

    private void showConnectedStudents() {
        StringBuilder studentNames = new StringBuilder("Connected Students:\n");
        for (StudentHandler student : students) {
            studentNames.append(student.getStudentName()).append("\n");
        }
        JOptionPane.showMessageDialog(frame, studentNames.toString());
    }

    private void lockAllStudents() {
        for (StudentHandler student : students) {
            student.sendCommand("LOCK");
        }
    }

    private void unlockAllStudents() {
        for (StudentHandler student : students) {
            student.sendCommand("UNLOCK");
        }
    }

    private void startScreenSharing() {
        screenBroadcaster = new ScreenBroadcaster(students);
        screenBroadcaster.start();
        startShareButton.setEnabled(false);
        stopShareButton.setEnabled(true);
        sendCommandToAll("TEACHER_SHARING_STARTED");
    }

    private void stopScreenSharing() {
        if (screenBroadcaster != null) {
            screenBroadcaster.stopBroadcasting();
            screenBroadcaster = null;
        }
        startShareButton.setEnabled(true);
        stopShareButton.setEnabled(false);
        sendCommandToAll("TEACHER_SHARING_STOPPED");
    }

    private void sendCommandToAll(String command) {
        for (StudentHandler student : students) {
            student.sendCommand(command);
        }
    }
}

// **Handles sending teacher's screen to students**
class ScreenBroadcaster extends Thread {
    private List<StudentHandler> students;
    private boolean running = true;
    private Robot robot;
    private Rectangle screenRect;

    public ScreenBroadcaster(List<StudentHandler> students) {
        this.students = students;
        try {
            robot = new Robot();
            Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
            screenRect = new Rectangle(screenSize);
        } catch (AWTException e) {
            e.printStackTrace();
        }
    }

    public void stopBroadcasting() {
        running = false;
    }

    public void run() {
        try {
            while (running) {
                BufferedImage screenCapture = robot.createScreenCapture(screenRect);
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                ImageIO.write(screenCapture, "jpg", baos);
                byte[] imageBytes = baos.toByteArray();

                for (StudentHandler student : students) {
                    student.sendScreen(imageBytes);
                }
                Thread.sleep(500);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}

// **Handles individual student connections**
class StudentHandler extends Thread {
    private Socket studentSocket;
    private ObjectInputStream input;
    private ObjectOutputStream output;
    private String studentName;
    private List<StudentHandler> students;
    private JInternalFrame studentFrame;
    private JLabel studentScreenLabel;

    public StudentHandler(Socket socket, JDesktopPane desktop, List<StudentHandler> students) {
        this.studentSocket = socket;
        this.students = students;
        try {
            input = new ObjectInputStream(socket.getInputStream());
            output = new ObjectOutputStream(socket.getOutputStream());
            studentName = (String) input.readObject();

            // Create a new internal frame for the student's screen
            studentFrame = new JInternalFrame(studentName, true, true, true, true);
            studentFrame.setSize(800, 600);
            studentScreenLabel = new JLabel();
            studentFrame.add(new JScrollPane(studentScreenLabel));
            desktop.add(studentFrame);
            studentFrame.setVisible(true);

            start();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public String getStudentName() {
        return studentName;
    }

    public void sendCommand(String command) {
        try {
            output.writeObject(command);
            output.flush();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void sendScreen(byte[] imageBytes) {
        try {
            output.writeObject(imageBytes);
            output.flush();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void run() {
        try {
            while (true) {
                Object obj = input.readObject();
                if (obj instanceof byte[]) {
                    // Display the student's screen
                    ImageIcon imageIcon = new ImageIcon((byte[]) obj);
                    studentScreenLabel.setIcon(imageIcon);
                    studentScreenLabel.repaint();
                }
            }
        } catch (Exception e) {
            closeStudent();
        }
    }

    private void closeStudent() {
        try {
            students.remove(this);
            input.close();
            output.close();
            studentSocket.close();
            studentFrame.dispose();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}