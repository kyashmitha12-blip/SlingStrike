if (typeof window.slingStrikeStart !== "function") {
  document.getElementById("game-status").textContent = "The Java game bundle did not load.";
  throw new Error("TeaVM did not expose the SlingStrike game entry point.");
}

window.slingStrikeStart();
