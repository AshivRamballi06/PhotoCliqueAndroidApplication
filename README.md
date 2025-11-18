# PhotoClique

PhotoClique is a collaborative photo-sharing Android app built with Kotlin and Firebase Realtime Database (REST API).  
Users can create albums, invite others via join codes, upload images (Base64-encoded), and browse shared photos with friends.
---
## Group members
St10282017 Ashiv Ramballi and 
St10257954 Krisha Gandhi
---
## GitHub Link
[https://github.com/VCPTA/bca3-prog7314-part-2-submission-ST10282017.git](https://github.com/VCPTA/bca3-prog7314-poe-submission-ST10282017.git)
---
## PhotoClique app demonstration (YouTube)
[


https://youtu.be/82XO8ODTl_Y](https://youtu.be/PwwuDIKBUv8)

Video Highlights:
- Creating an album and generating a join code  
- Joining an album using a code  
- Adding an image with filters  
- Viewing album activity updates  
- Automated test passing on GitHub Actions
---
## User Defined features

### Feature 1: Code-Based Album Joining
PhotoClique uses a join code system that allows users to enter a short, unique code to join an existing album.  
When an album is created, a random alphanumeric join code (e.g., AB4F9X2Z) is generated and stored in Firebase.  
Users can share this code with friends — anyone who enters it in the “Join Album” screen gains access to that shared album.  
This system ensures privacy, **easy collaboration, and eliminates the need for manual invitations.

---

### Feature 2: Image Filters Before Upload
Before uploading an image to an album, users can apply basic photo filters such as brightness, contrast, or color tone adjustments.  
This gives each image a personalized look directly inside the app, without requiring an external photo editor.  
The filtered image is then Base64-encoded and uploaded to Firebase as part of the album’s image collection.  
This feature enhances creativity and user engagement by allowing simple photo editing before sharing.

---

### Feature 3: Album Activity Notifications
Each album includes an activity tracker that keeps the album owner informed whenever:
- A new member joins the album (via join code)
- A user adds a new photo  

These events are displayed in the album’s “Activity” section and can also trigger toast or in-app notifications.  
The activity feed helps album owners monitor participation, **encourage collaboration, and maintain visibility of shared updates.

## Requirements

Before building or running this project, ensure you have:

| Requirement | Version | Description |
|--------------|----------|-------------|
| Android Studio | Ladybug or newer | Required IDE for Android development |
| Gradle | 8.0+ | Automatically handled by Android Studio |
| Kotlin | 1.9+ | Primary language for all code |
| JDK | 17 | Used by Gradle to compile the project |
| Firebase | Realtime Database + Authentication | Used for album data, users, and storage |
| Google Services | Valid google-services.json file | Must be in /app/ for Firebase config |
| Internet Access | Required | For Firebase reads/writes |

---

## API & Backend

PhotoClique uses Firebase’s REST APIs through the official Firebase Android SDK.

Even though you don’t manually send HTTP requests, the SDK communicates with these REST endpoints behind the scenes.

| API | Endpoint Example | Description |
|------|------------------|-------------|
| Firebase Realtime Database REST API | https://<your-project-id>.firebaseio.com/Albums.json | Stores and retrieves album, image, and user data in JSON format. |
| Firebase Authentication REST API | https://identitytoolkit.googleapis.com/v1/accounts:* | Handles account creation, sign-in, and secure token validation. |
| Firebase SDK Transport Layer | https://firebase.googleapis.com/ | Handles configuration, authentication, and HTTPS transport. |

All data is stored in the Realtime Database as structured JSON and synced live with connected clients.  
The app’s Firebase calls (like FirebaseDatabase.getInstance().reference.child("Albums")) automatically translate into RESTful HTTPS requests to these APIs.


---
## Automated Test Running Successfully

<img width="1561" height="492" alt="image" src="https://github.com/user-attachments/assets/d0771ead-74de-4d47-b49d-267049e0538d" />




This screenshot shows the CI pipeline passing all unit tests and successfully building the APK artifact.

---
# PhotoClique — Comprehensive Documentation Report

PhotoClique is an Android application developed to provide users with a collaborative platform for sharing and managing photos in real time.  
The app allows individuals to create shared albums, **invite others using unique join codes, **apply filters to photos before uploading, and **view a live activity feed that records when members join or contribute new photos.  
Built using Kotlin, PhotoClique leverages the **Firebase Realtime Database REST API for storing and synchronizing user and album data across devices.

---

#### Purpose of the Application

The main purpose of PhotoClique is to simplify the process of group photo sharing.  
Traditional methods, such as sending images through messaging apps, often result in disorganization and duplication.  
PhotoClique eliminates this issue by creating a centralized, shared album environment where multiple users can upload and view photos simultaneously.  

This approach is particularly useful for families, event participants, and social groups who wish to gather memories in one place.  
The app encourages collaboration, enhances accessibility, and provides an organized, cloud-based solution for media sharing.

---

#### Design Considerations

PhotoClique was designed with three key principles in mind: simplicity, scalability, and security.  
The interface emphasizes usability, with clear icons, intuitive navigation, and minimal clutter to ensure that users of all technical backgrounds can interact with it effortlessly.  
Each major feature — album creation, joining, uploading, and viewing — is accessible with just a few taps.

Scalability was achieved through Firebase’s Realtime Database, which supports cloud synchronization and concurrent data access.  
This enables multiple users to update shared albums in real time without performance degradation.

Security was ensured by integrating Firebase Authentication, allowing only verified users to access and contribute to albums.  
Data models such as Album, UserAccount, and AlbumActivity maintain a clean structure for storing information consistently.

Image uploads are processed using Base64 encoding to ensure smooth handling within the Firebase REST API framework.  
This approach ensures compatibility across devices and avoids the overhead of file hosting.  
Furthermore, asynchronous operations prevent the UI from freezing during uploads, creating a smooth and responsive user experience.

---

#### Main Features

##### 1. Code-Based Album Joining
Users can join albums using unique invitation codes, ensuring privacy and controlled access without the need for external sharing links.

##### 2. Apply Filters Before Uploading
Users can apply image filters before uploading photos, enhancing visual appeal and offering creative flexibility.

##### 3. Real-Time Album Activity
The album activity page displays real-time updates, showing when users join an album or upload new photos.  
This promotes transparency and engagement among collaborators.

---

#### Use of Firebase REST API

PhotoClique interacts with Firebase through the Realtime Database REST API, which enables efficient reading and writing of data in JSON format.  
Typical endpoints include album lists, photo metadata, and activity logs.

This API provides fast synchronization and reliable cloud storage, making it ideal for collaborative mobile applications that require real-time updates.

Example Firebase REST endpoints:
https://<your-project-id>.firebaseio.com/Albums.json
https://<your-project-id>.firebaseio.com/AlbumActivity.json


---

#### Utilization of GitHub and GitHub Actions

Throughout development, GitHub was used for version control, issue tracking, and collaborative code management.  
The project employs GitHub Actions for automated testing and continuous integration.

Whenever code is pushed to the repository, the workflow:
1. Runs Gradle-based unit tests (./gradlew test)
2. Compiles the project
3. Builds APK and AAB artifacts
4. Uploads these builds for verification and review

This process ensures that each build is stable, tested, and error-free before release.  
Automated CI/CD eliminates human error, increases efficiency, and maintains professional project integrity.

---

#### Conclusion

In conclusion, PhotoClique combines effective design, real-time cloud technology, and automated development pipelines to deliver a modern and user-friendly photo-sharing experience.  
Its integration with the Firebase REST API ensures scalability and synchronization, while GitHub Actions provides a reliable continuous integration system.  

The app demonstrates strong design discipline, technical depth, and adherence to professional development standards — making it both functional and maintainable for future expansion.

---

> Developed using Kotlin, Firebase Realtime Database (REST API), and GitHub Actions for CI/CD automation.


---
## Quick Start (Build & Run)

### 1. Clone the project
```bash
git clone https://github.com/<your-username>/PhotoClique.git
cd PhotoClique
---
2. Open in Android Studio

Open Android Studio Ladybug or newer

Select Open an existing project

Choose the cloned folder

3. Configure Firebase

Place your google-services.json file into the /app module.

Ensure Firebase Authentication & Realtime Database are enabled in the Firebase console.

4. Run the App

Select a device or emulator

Click Run ▶ to install and launch PhotoClique.
