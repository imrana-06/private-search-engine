// ==========================================
// 1. DOM ELEMENTS
// ==========================================

const searchForm = document.getElementById("searchForm");
const searchInput = document.getElementById("searchInput");
const searchResults = document.getElementById("searchResults");
const pagination = document.getElementById("pagination");

const voiceButton = document.getElementById("voiceButton");

const cameraButton = document.getElementById("cameraButton");
const cameraModal = document.getElementById("cameraModal");
const cameraPreview = document.getElementById("cameraPreview");
const closeCameraButton = document.getElementById("closeCameraButton");
const captureButton = document.getElementById("captureButton");
const cameraCanvas = document.getElementById("cameraCanvas");


// ==========================================
// 2. SEARCH SETTINGS
// ==========================================

let currentPage = 0;
const pageSize = 10;
let currentQuery = "";
let currentOCRText = "";
let currentOCRSearchId = "";

// ==========================================
// 3. NORMAL SEARCH
// ==========================================

searchForm.addEventListener("submit", function (event) {
    event.preventDefault();

    currentQuery = searchInput.value.trim();
    currentPage = 0;
    currentOCRText = "";
    currentOCRSearchId = "";

    if (!currentQuery) {
        searchResults.textContent = "Please enter something to search.";
        pagination.innerHTML = "";
        return;
    }

    performSearch(currentQuery, currentPage);
});


async function performSearch(query, page) {

    searchResults.textContent = "Searching...";
    pagination.innerHTML = "";
    currentOCRText = "";
    currentOCRSearchId = null;

    try {
        const response = await fetch(
            `/api/documents/search?query=${encodeURIComponent(query)}&page=${page}&size=${pageSize}`
        );

        if (!response.ok) {
            throw new Error("Something went wrong.");
        }

        const data = await response.json();

        displaySearchResults(data);

    } catch (error) {
        console.error("Search error:", error);

        searchResults.textContent =
            "Unable to perform search. Please try again.";
    }
}

async function performOCRSearch(page) {

    pagination.innerHTML = "";

    try {
        const formData = new FormData();

        formData.append("extractedText", currentOCRText);
        formData.append("page", page);
        formData.append("size", pageSize);
        formData.append("searchId", currentOCRSearchId);

        const response = await fetch("/api/documents/ocr", {
            method: "POST",
            body: formData
        });

        if (!response.ok) {
            throw new Error("Something went wrong.");
        }

        const data = await response.json();

        currentOCRSearchId = data.searchId;

        displayOCRResults(data.results);

    } catch (error) {
        console.error("OCR search error:", error);

        searchResults.textContent =
            "Unable to perform OCR search. Please try again.";
    }
}


// ==========================================
// 4. DISPLAY SEARCH RESULTS
// ==========================================

function displaySearchResults(data) {

    searchResults.innerHTML = "";
    pagination.innerHTML = "";

    const documents = data.content || [];

    if (documents.length === 0) {
        searchResults.textContent = "No matching documents found.";
        return;
    }

    documents.forEach(doc => {

        const result = document.createElement("div");
        result.classList.add("result-card");

        const title = document.createElement("h3");
        title.textContent = doc.title;

        const content = document.createElement("p");

        const preview = (doc.content || "").length > 200
            ? doc.content.substring(0, 200) + "..."
            : doc.content;

        content.textContent = preview;

        const link = document.createElement("a");
        link.href = doc.url;
        link.textContent = "Visit source";
        link.target = "_blank";
        link.rel = "noopener noreferrer";

        result.appendChild(title);
        result.appendChild(content);
        result.appendChild(link);

        searchResults.appendChild(result);
    });

    renderPagination(data);
}


// ==========================================
// 5. PAGINATION
// ==========================================

function renderPagination(data) {

    pagination.innerHTML = "";

    currentPage = data.number;

    const pageInfo = document.createElement("span");

    pageInfo.textContent =
        `Page ${data.number + 1} of ${data.totalPages}`;

    const previousButton = document.createElement("button");

    previousButton.textContent = "Previous";
    previousButton.disabled = data.first;

    previousButton.addEventListener("click", function () {
        if (currentOCRText) {
            performOCRSearch(currentPage - 1);
        } else {
            performSearch(currentQuery, currentPage - 1);
        }
    });

    const nextButton = document.createElement("button");

    nextButton.textContent = "Next";
    nextButton.disabled = data.last;

    nextButton.addEventListener("click", function () {
        if (currentOCRText) {
            performOCRSearch(currentPage + 1);
        } else {
            performSearch(currentQuery, currentPage + 1);
        }
    });

    pagination.appendChild(previousButton);
    pagination.appendChild(pageInfo);
    pagination.appendChild(nextButton);
}

// ==========================================
// 6. VOICE SEARCH
// ==========================================

const SpeechRecognition =
    window.SpeechRecognition || window.webkitSpeechRecognition;

if (!SpeechRecognition) {

    voiceButton.disabled = true;
    voiceButton.title =
        "Voice search is not supported in this browser.";

} else {

    const recognition = new SpeechRecognition();

    recognition.continuous = false;
    recognition.interimResults = false;

    // Preserve the original microphone icon exactly
    const originalVoiceIcon = voiceButton.innerHTML;

    function restoreVoiceIcon() {
        voiceButton.innerHTML = originalVoiceIcon;
    }

    voiceButton.addEventListener("click", function () {

        try {
            recognition.start();
        } catch (error) {
            console.error("Voice start error:", error);
        }
    });

    recognition.onstart = function () {
        voiceButton.textContent = "🔴";
    };

    recognition.onresult = function (event) {

        const spokenText = event.results[0][0].transcript;

        searchInput.value = spokenText;

        searchForm.requestSubmit();
    };

    recognition.onend = function () {
        restoreVoiceIcon();
    };

    recognition.onerror = function (event) {

        console.error("Speech recognition error:", event.error);

        restoreVoiceIcon();
    };
}

// ==========================================
// 7. CAMERA SETTINGS
// ==========================================

let cameraStream = null;


function stopCamera() {

    if (cameraStream) {
        cameraStream.getTracks().forEach(track => track.stop());
        cameraStream = null;
    }

    cameraPreview.srcObject = null;
    cameraModal.hidden = true;
}


// ==========================================
// 8. OPEN CAMERA
// ==========================================

cameraButton.addEventListener("click", async function () {

    try {

        if (!navigator.mediaDevices ||
            !navigator.mediaDevices.getUserMedia) {

            throw new Error("Camera access is not supported.");
        }

        cameraStream = await navigator.mediaDevices.getUserMedia({
            video: { facingMode: "user" },
            audio: false
        });

        cameraPreview.srcObject = cameraStream;
        cameraModal.hidden = false;

        await cameraPreview.play();

    } catch (error) {

        console.error("Camera error:", error);

        stopCamera();

        alert("Unable to access camera. Please allow camera permission.");
    }
});


// ==========================================
// 9. CLOSE CAMERA
// ==========================================

closeCameraButton.addEventListener("click", function () {
    stopCamera();
});


// ==========================================
// 10. CAPTURE PHOTO AND PERFORM OCR
// ==========================================

captureButton.addEventListener("click", function () {

    if (!cameraPreview.videoWidth || !cameraPreview.videoHeight) {
        alert("Camera is not ready. Please try again.");
        return;
    }

    const context = cameraCanvas.getContext("2d");

    cameraCanvas.width = cameraPreview.videoWidth;
    cameraCanvas.height = cameraPreview.videoHeight;

    context.drawImage(
        cameraPreview,
        0,
        0,
        cameraCanvas.width,
        cameraCanvas.height
    );

    cameraCanvas.toBlob(async function (blob) {

        if (!blob) {
            alert("Unable to capture photo. Please try again.");
            return;
        }

        console.log("Captured image:", blob.size, blob.type);

        const imageFile = new File(
            [blob],
            "camera-capture.jpg",
            { type: "image/jpeg" }
        );

        const formData = new FormData();

        formData.append("image", imageFile);

        currentOCRSearchId = "";
        currentOCRText = "";
        currentQuery = "";
        currentPage = 0;

        searchInput.value = "";

        searchResults.textContent =
            "Extracting text and searching...";

        pagination.innerHTML = "";

        stopCamera();

        try {

            const response = await fetch("/api/documents/ocr", {
                method: "POST",
                body: formData
            });

            if (!response.ok) {
                const errorMessage = await response.text();
                throw new Error(errorMessage);
            }

            const data = await response.json();

            console.log("OCR response:", data);

            currentOCRSearchId = data.searchId;
            currentPage = 0;

            currentOCRText = data.extractedText || "";
            currentOCRSearchId = data.searchId || null;
            currentPage = 0;

            if (data.results) {
                displayOCRResults(data.results);
            } else {
                searchResults.textContent =
                    "OCR completed, but no search results were returned.";
            }

        } catch (error) {

            console.error("OCR search error:", error);

            searchResults.textContent =
                "Unable to extract text. Please try again.";
        }

    }, "image/jpeg", 0.9);
});


// ==========================================
// 11. DISPLAY OCR SEARCH RESULTS
// ==========================================

function displayOCRResults(data) {

    searchResults.innerHTML = "";

    const extractedTextElement = document.createElement("p");
    extractedTextElement.textContent =
        "Extracted text: " + currentOCRText;

    searchResults.appendChild(extractedTextElement);

    const heading = document.createElement("h3");
    heading.textContent = "Related search results";

    searchResults.appendChild(heading);

    const documents = data.content || [];

    if (documents.length === 0) {

        const message = document.createElement("p");
        message.textContent = "No matching documents found.";

        searchResults.appendChild(message);

        renderPagination(data);
        return;
    }

    documents.forEach(doc => {

        const result = document.createElement("div");
        result.classList.add("result-card");

        const title = document.createElement("h3");
        title.textContent = doc.title;

        const content = document.createElement("p");

        const preview = (doc.content || "").length > 200
            ? doc.content.substring(0, 200) + "..."
            : doc.content;

        content.textContent = preview;

        const link = document.createElement("a");
        link.href = doc.url;
        link.textContent = "Visit source";
        link.target = "_blank";
        link.rel = "noopener noreferrer";

        result.appendChild(title);
        result.appendChild(content);
        result.appendChild(link);

        searchResults.appendChild(result);
    });

    renderPagination(data);
}