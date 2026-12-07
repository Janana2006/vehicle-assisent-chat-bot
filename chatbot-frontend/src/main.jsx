import React from "react";
import { createRoot } from "react-dom/client";
import ChatBot from "./ChatBot.jsx";
import "./chatbot.css";

/** Shows the error on screen instead of a blank page, so problems are easy to see. */
class ErrorBoundary extends React.Component {
  state = { error: null };
  static getDerivedStateFromError(error) { return { error }; }
  render() {
    if (!this.state.error) return this.props.children;
    return (
      <div style={{ padding: 24, fontFamily: "system-ui", maxWidth: 700, margin: "0 auto" }}>
        <h2>Something went wrong in the page</h2>
        <pre style={{ background: "#fdeceb", color: "#b42318", padding: 14, borderRadius: 10, whiteSpace: "pre-wrap" }}>
          {String(this.state.error?.stack || this.state.error)}
        </pre>
        <p>Send this message to your developer helper, then press Ctrl+F5 after fixing.</p>
      </div>
    );
  }
}

createRoot(document.getElementById("root")).render(
  <ErrorBoundary><ChatBot /></ErrorBoundary>
);
