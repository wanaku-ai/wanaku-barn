import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { TopologyPage } from "./TopologyPage";
import "./styles.scss";

const container = document.getElementById("root");
if (container)
  createRoot(container).render(
    <StrictMode>
      <TopologyPage />
    </StrictMode>,
  );
