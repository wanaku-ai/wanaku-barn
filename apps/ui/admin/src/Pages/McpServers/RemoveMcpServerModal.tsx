import { useState } from "react";
import { InlineNotification, Modal } from "@carbon/react";
import { deleteApiV1McpServersName } from "../../api/wanaku-router-api";
import { getErrorMessage } from "../../utils/error";

interface RemoveMcpServerModalProps {
  name: string;
  onClose: () => void;
  onRemoved: () => void;
}

export function RemoveMcpServerModal({
  name,
  onClose,
  onRemoved,
}: RemoveMcpServerModalProps) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const remove = async () => {
    setBusy(true);
    setError(null);
    try {
      await deleteApiV1McpServersName(name);
      onRemoved();
    } catch (cause) {
      setError(getErrorMessage(cause));
      setBusy(false);
    }
  };

  return (
    <Modal
      open
      danger
      modalHeading={`Remove ${name}?`}
      primaryButtonText={busy ? "Removing…" : "Remove"}
      secondaryButtonText="Cancel"
      primaryButtonDisabled={busy}
      preventCloseOnClickOutside
      onRequestSubmit={() => void remove()}
      onRequestClose={() => {
        if (!busy) onClose();
      }}
    >
      <p>
        This removes the MCP server from the collection. If the router has a
        forward for it, the router keeps that forward.
      </p>
      {error && (
        <InlineNotification
          kind="error"
          title="Could not remove the MCP server"
          subtitle={error}
          hideCloseButton
        />
      )}
    </Modal>
  );
}
