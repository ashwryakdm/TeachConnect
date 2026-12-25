import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import java.net.*;
import java.io.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;

public class Student {
    private JFrame loginFrame, dashboardFrame, teacherScreenFrame;
    private JTextField nameField, ipField, portField;
    private JButton connectButton, startShareButton, stopShareButton, viewTeacherConsoleButton;
    private Socket socket;
    private ObjectOutputStream out;
    private ObjectInputStream input;
    private boolean running = true;
    private JLabel teacherScreenLabel;
    private boolean teacherSharing = false;
    private ScreenSender screenSender; // Reference to the ScreenSender thread

    public static void main(String[] args) {
        new Student().showLoginScreen();
    }

    private void showLoginScreen() {
        loginFrame = new JFrame("Student Login");
        loginFrame.setSize(400, 300);
        loginFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        loginFrame.setLayout(new GridLayout(5, 2));

        loginFrame.add(new JLabel("Student Name:"));
        nameField = new JTextField();
        loginFrame.add(nameField);

        loginFrame.add(new JLabel("Teacher's IP:"));
        ipField = new JTextField();
        loginFrame.add(ipField);

        loginFrame.add(new JLabel("Teacher's Port:"));
        portField = new JTextField();
        loginFrame.add(portField);

        connectButton = new JButton("Connect to Teacher");
        loginFrame.add(new JLabel()); // Empty cell for spacing
        loginFrame.add(connectButton);

        connectButton.addActionListener(e -> connectToTeacher());

        loginFrame.setVisible(true);
    }

    private void showDashboard() {
        loginFrame.dispose(); // Close login window

        dashboardFrame = new JFrame("Student Dashboard");
        dashboardFrame.setSize(400, 300);
        dashboardFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        dashboardFrame.setLayout(new GridLayout(4, 1));

        viewTeacherConsoleButton = new JButton("View Teacher Console");
        viewTeacherConsoleButton.setEnabled(false);
        startShareButton = new JButton("Start Screen Sharing");
        stopShareButton = new JButton("Stop Screen Sharing");
        stopShareButton.setEnabled(false);

        dashboardFrame.add(viewTeacherConsoleButton);
        dashboardFrame.add(startShareButton);
        dashboardFrame.add(stopShareButton);

        startShareButton.addActionListener(e -> startScreenSharing());
        stopShareButton.addActionListener(e -> stopScreenSharing());
        viewTeacherConsoleButton.addActionListener(e -> openTeacherConsole());

        dashboardFrame.setVisible(true);
    }

    private void connectToTeacher() {
        try {
            String studentName = nameField.getText();
            String teacherIP = ipField.getText();
            int port = Integer.parseInt(portField.getText());

            socket = new Socket(teacherIP, port);
            out = new ObjectOutputStream(socket.getOutputStream());
            input = new ObjectInputStream(socket.getInputStream());
            out.writeObject(studentName);

            new Thread(this::listenForCommands).start();

            // Initialize ScreenSender but do not start it yet
            screenSender = new ScreenSender(socket, out);

            showDashboard();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(loginFrame, "Connection failed! Check IP and Port.", "Error", JOptionPane.ERROR_MESSAGE);
            e.printStackTrace();
        }
    }

    private void startScreenSharing() {
        try {
            out.writeObject("START_SHARING");
            startShareButton.setEnabled(false);
            stopShareButton.setEnabled(true);
            if (!screenSender.isRunning()) { // Only start if not already running
                screenSender.startSending();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void stopScreenSharing() {
        try {
            out.writeObject("STOP_SHARING");
            stopShareButton.setEnabled(false);
            startShareButton.setEnabled(true);
            screenSender.stopSending(); // Stop the ScreenSender thread
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void listenForCommands() {
        try {
            while (running) {
                Object obj = input.readObject();
                if (obj instanceof String) {
                    String command = (String) obj;
                    if (command.equals("TEACHER_SHARING_STARTED")) {
                        teacherSharing = true;
                        viewTeacherConsoleButton.setEnabled(true);
                    } else if (command.equals("TEACHER_SHARING_STOPPED")) {
                        teacherSharing = false;
                        viewTeacherConsoleButton.setEnabled(false);
                        if (teacherScreenFrame != null) {
                            teacherScreenFrame.dispose();
                        }
                    }
                } else if (obj instanceof byte[]) {
                    if (teacherSharing) {
                        displayTeacherScreen((byte[]) obj);
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void openTeacherConsole() {
        if (teacherScreenFrame == null) {
            teacherScreenFrame = new JFrame("Teacher's Screen");
            teacherScreenFrame.setSize(800, 600);
            teacherScreenLabel = new JLabel();
            teacherScreenFrame.add(new JScrollPane(teacherScreenLabel));
            teacherScreenFrame.setVisible(true);
        }
    }

    private void displayTeacherScreen(byte[] imageBytes) {
        if (teacherScreenFrame == null) {
            openTeacherConsole();
        }
        ImageIcon imageIcon = new ImageIcon(imageBytes);
        teacherScreenLabel.setIcon(imageIcon);
        teacherScreenLabel.repaint();
    }
}

// **ScreenSender - Sends Student's Screen to Teacher**
class ScreenSender extends Thread {
    private Socket socket;
    private ObjectOutputStream oos;
    private Robot robot;
    private Rectangle screenRect;
    private boolean running = false; // Controlled by start/stop methods

    public ScreenSender(Socket socket, ObjectOutputStream oos) {
        this.socket = socket;
        this.oos = oos;
        try {
            robot = new Robot();
            Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
            screenRect = new Rectangle(screenSize);
        } catch (AWTException e) {
            e.printStackTrace();
        }
    }

    public void startSending() {
        if (!running) {
            running = true;
            new Thread(this).start(); // Run in a new thread
        }
    }

    public void stopSending() {
        running = false;
    }

    public boolean isRunning() {
        return running;
    }

    public void run() {
        try {
            while (running) {
                BufferedImage image = robot.createScreenCapture(screenRect);

                // Compress image to reduce memory usage
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                ImageIO.write(image, "jpg", baos);
                byte[] imageBytes = baos.toByteArray();

                oos.writeObject(imageBytes);
                oos.flush();
                oos.reset();

                Thread.sleep(200); // Adjust frame rate to reduce lag
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
