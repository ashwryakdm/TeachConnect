# TeachConnect
Lightweight Java client–server screen-sharing app for local networks (Wi-Fi/LAN) using Teacher and Student apps.

# Java Screen Share (Teacher & Student)

A simple Java client–server application for sharing screens across laptops on the same local network (Wi-Fi or LAN).

## Project Structure

- `Teacher.java` — Host application that listens for incoming connections and manages screen broadcasting (`ScreenBroadcaster`, `StudentHandler`).
- `Student.java` — Client application that connects to the teacher laptop over the local network (`ScreenSender`).

## Requirements

- Java Development Kit (JDK) installed and added to `PATH`
- Both laptops connected to the same Wi-Fi network, hotspot, or LAN

## How to Run

### 1. Compile the source files

Open Command Prompt or a terminal in the project folder and run:

```bash
javac Teacher.java Student.java
