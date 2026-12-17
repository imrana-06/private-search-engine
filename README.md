# Private Search Engine

Private Search Engine is a web-based application that allows users to search for information using both locally stored documents and external search results.

The application first searches for matching documents stored in a MySQL database. If there aren't enough relevant results, it uses SearXNG to retrieve additional results from external sources. These results are also saved in the database so they can be reused in future searches.

It also includes a camera-based OCR feature that captures images containing text and extracts the text using Tesseract OCR. The extracted text is then used to search for relevant information.

## Features

- **Keyword Search:** Search for information using keywords.
- **Local Search:** Find matching documents stored in the MySQL database.
- **External Search:** Retrieve additional search results through SearXNG when local results are insufficient.
- **Result Caching:** Save external search results in MySQL so they can be reused in future searches.
- **Camera-Based OCR Search:** Capture an image containing text using the camera and extract its text using Tesseract OCR to perform a search.
- **Pagination:** Browse search results across multiple pages.
- **Duplicate Prevention:** Avoid storing duplicate documents when saving external search results.

## Technologies Used

- **Language:** Java 21
- **Backend:** Spring Boot
- **Database:** MySQL
- **External Search:** SearXNG
- **OCR:** Tesseract OCR
- **Frontend:** HTML, CSS, JavaScript
- **Build Tool:** Maven

## Screenshots

### Home Page
![Home Page](screenshots/home.png)

### Search Results

![Search Results](screenshots/search-result.png)

### OCR Search
![OCR Search](screenshots/ocr-result.png)

## Project Structure

```text
private-search-engine/
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/searchengine/private_search_engine/
│   │   │       ├── controller/
│   │   │       ├── dto/
│   │   │       ├── entity/
│   │   │       ├── exception/
│   │   │       ├── ocr/
│   │   │       ├── repository/
│   │   │       └── service/
│   │   └── resources/
│   │       ├── static/
│   │       └── application.properties
│   └── test/
├── pom.xml
└── README.md
```

## Requirements

Before running the application, make sure you have:

- Java 21 or later
- MySQL
- Maven (or use the included Maven Wrapper)
- Docker Desktop
- Tesseract OCR

## Setup and Installation

### 1. Clone the repository

```bash
git clone YOUR_GITHUB_REPOSITORY_URL
```

Move into the project directory:

```bash
cd private-search-engine
```

### 2. Create the MySQL database

Open MySQL and run:

```sql
CREATE DATABASE private_search_engine;
```

### 3. Configure environment variables

Set the following environment variables on your system:

```text
DB_PASSWORD=your_mysql_password
TESSERACT_PATH=path_to_tesseract.exe
TESSDATA_PATH=path_to_tessdata_folder
```

Update `application.properties` if your MySQL username or database configuration is different.

### 4. Start SearXNG

Make sure Docker Desktop is running and start your SearXNG container.

The application expects SearXNG to be available at:

```text
http://localhost:8080
```

### 5. Run the application

On Windows:

```bash
.\mvnw.cmd spring-boot:run
```

Or run the main class:

```text
PrivateSearchEngineApplication.java
```

### 6. Open the application

Once the application starts, open:

```text
http://localhost:8081
```

## Running Tests

To run the test suite, execute:

```bash
.\mvnw.cmd test
```

## How It Works

1. The user enters keywords in the search box.
2. The application searches for matching documents in the MySQL database.
3. If fewer than three matching documents are found, it requests additional results from SearXNG.
4. External results are saved in MySQL to avoid fetching the same results repeatedly.
5. For OCR search, the user captures an image containing text using the camera. Tesseract OCR extracts the text, which is then used to perform a search.

