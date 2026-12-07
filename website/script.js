// Set this to the direct APK URL from a published GitHub Release.
const APK_DOWNLOAD_URL = "";

if (APK_DOWNLOAD_URL) {
  document.querySelectorAll(".apk-button").forEach((button) => {
    const link = document.createElement("a");
    link.className = button.className;
    link.href = APK_DOWNLOAD_URL;
    link.download = "";
    link.textContent = "Download the APK";
    button.replaceWith(link);
  });
}
