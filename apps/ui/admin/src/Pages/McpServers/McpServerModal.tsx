import { useState } from "react";
import { InlineNotification, Modal, TextArea, TextInput } from "@carbon/react";
import {
  postApiV1McpServers,
  putApiV1McpServersName,
} from "../../api/wanaku-router-api";
import type { McpServer } from "../../models";
import { getErrorMessage } from "../../utils/error";

interface McpServerModalProps {
  /** The server to edit. Without it, the dialog adds a server. */
  server?: McpServer;
  onClose: () => void;
  onSaved: () => void;
}

export function McpServerModal({
  server,
  onClose,
  onSaved,
}: McpServerModalProps) {
  const [name, setName] = useState(server?.name ?? "");
  const [url, setUrl] = useState(server?.url ?? "");
  const [description, setDescription] = useState(server?.description ?? "");
  const [namespace, setNamespace] = useState(server?.namespace ?? "");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const save = async () => {
    setBusy(true);
    setError(null);
    const edited: McpServer = {
      name: name.trim(),
      url: url.trim(),
      description: description.trim() || undefined,
      namespace: namespace.trim() || undefined,
    };
    try {
      if (server) await putApiV1McpServersName(server.name, edited);
      else await postApiV1McpServers(edited);
      onSaved();
    } catch (cause) {
      setError(getErrorMessage(cause));
      setBusy(false);
    }
  };

  return (
    <Modal
      open
      modalHeading={server ? `Edit ${server.name}` : "Add MCP server"}
      primaryButtonText={busy ? "Saving…" : "Save"}
      secondaryButtonText="Cancel"
      primaryButtonDisabled={busy || !name.trim() || !url.trim()}
      preventCloseOnClickOutside
      onRequestSubmit={() => void save()}
      onRequestClose={() => {
        if (!busy) onClose();
      }}
    >
      <div className="mcp-servers__fields">
        {error && (
          <InlineNotification
            kind="error"
            title="Could not save the MCP server"
            subtitle={error}
            hideCloseButton
          />
        )}
        {server && (
          <p>
            This does not change the router. To apply an update, first remove
            the forward from the router, and then add the server again.
          </p>
        )}
        <TextInput
          id="mcp-server-name"
          labelText="Name"
          helperText={
            server
              ? "The name cannot change."
              : "Use letters, digits, '.', '_' or '-'. The router uses it as the forward name."
          }
          readOnly={Boolean(server)}
          value={name}
          onChange={(event) => setName(event.target.value)}
        />
        <TextInput
          id="mcp-server-url"
          labelText="URL"
          placeholder="http://weather:8080/mcp"
          helperText="The address of the MCP endpoint. Do not put credentials in it."
          value={url}
          onChange={(event) => setUrl(event.target.value)}
        />
        <TextArea
          id="mcp-server-description"
          labelText="Description (optional)"
          rows={3}
          enableCounter
          maxCount={1024}
          value={description}
          onChange={(event) => setDescription(event.target.value)}
        />
        <TextInput
          id="mcp-server-namespace"
          labelText="Namespace (optional)"
          placeholder="default"
          helperText="The router namespace for the forward."
          value={namespace}
          onChange={(event) => setNamespace(event.target.value)}
        />
      </div>
    </Modal>
  );
}
