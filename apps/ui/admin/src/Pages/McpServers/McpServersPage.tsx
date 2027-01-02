import { useCallback, useEffect, useState } from "react";
import {
  Button,
  DataTable,
  InlineNotification,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableHeader,
  TableRow,
  TableToolbar,
  TableToolbarContent,
} from "@carbon/react";
import { Add, Edit, Renew, Upload, TrashCan } from "@carbon/react/icons";
import {
  getApiV1McpServers,
  postApiV1McpServersNameApply,
} from "../../api/wanaku-router-api";
import type { McpServer, McpServerApplyResult } from "../../models";
import { getErrorMessage } from "../../utils/error";
import { McpServerModal } from "./McpServerModal";
import { RemoveMcpServerModal } from "./RemoveMcpServerModal";
import "./McpServers.scss";

interface Notice {
  kind: "success" | "warning" | "error";
  title: string;
  subtitle: string;
}

const headers = [
  { key: "name", header: "Name" },
  { key: "url", header: "URL" },
  { key: "description", header: "Description" },
  { key: "namespace", header: "Namespace" },
  { key: "actions", header: "Actions" },
];

function applyNotice(name: string, result?: McpServerApplyResult): Notice {
  if (!result?.available) {
    return {
      kind: "warning",
      title: `The router added ${name}, but cannot reach it`,
      subtitle: result?.statusMessage ?? "The router gave no reason.",
    };
  }
  return {
    kind: "success",
    title: `The router added ${name}`,
    subtitle: `Tools: ${result.toolsDiscovered ?? 0}, resources: ${result.resourcesDiscovered ?? 0}, prompts: ${result.promptsDiscovered ?? 0}.`,
  };
}

export function McpServersPage() {
  const [servers, setServers] = useState<McpServer[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [loadFailed, setLoadFailed] = useState(false);
  const [notice, setNotice] = useState<Notice | null>(null);
  const [isAdding, setIsAdding] = useState(false);
  const [editing, setEditing] = useState<McpServer | null>(null);
  const [removing, setRemoving] = useState<McpServer | null>(null);
  const [applying, setApplying] = useState<string | null>(null);

  const load = useCallback(async () => {
    setIsLoading(true);
    try {
      setServers((await getApiV1McpServers()).data.data ?? []);
      setLoadFailed(false);
    } catch (cause) {
      setLoadFailed(true);
      setNotice({
        kind: "error",
        title: "Could not load the MCP servers",
        subtitle: getErrorMessage(cause),
      });
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const reload = () => {
    setNotice(null);
    void load();
  };

  const apply = async (name: string) => {
    setApplying(name);
    setNotice(null);
    try {
      const response = await postApiV1McpServersNameApply(name);
      setNotice(applyNotice(name, response.data?.data));
    } catch (cause) {
      setNotice({
        kind: "error",
        title: `Could not add ${name} to the router`,
        subtitle: getErrorMessage(cause),
      });
    } finally {
      setApplying(null);
    }
  };

  return (
    <div className="mcp-servers">
      <h1 className="title">MCP Servers</h1>
      <p className="description">
        Keep a collection of MCP servers and add them to the router. A change
        here does not change the forwards that the router already has.
      </p>
      <div id="page-content">
        {notice && (
          <InlineNotification
            kind={notice.kind}
            title={notice.title}
            subtitle={notice.subtitle}
            onCloseButtonClick={() => setNotice(null)}
          />
        )}
        <DataTable
          rows={servers.map((server) => ({
            id: server.name,
            name: server.name,
            url: server.url,
            description: server.description ?? "",
            namespace: server.namespace ?? "default",
            actions: "",
          }))}
          headers={headers}
        >
          {({ rows, headers, getTableProps, getHeaderProps, getRowProps }) => (
            <TableContainer>
              <TableToolbar>
                <TableToolbarContent>
                  <Button
                    kind="ghost"
                    renderIcon={Renew}
                    hasIconOnly
                    iconDescription="Refresh"
                    disabled={isLoading}
                    onClick={reload}
                  />
                  <Button renderIcon={Add} onClick={() => setIsAdding(true)}>
                    Add MCP server
                  </Button>
                </TableToolbarContent>
              </TableToolbar>
              <div className="mcp-servers__scroll">
                <Table {...getTableProps()} aria-label="MCP servers">
                  <TableHead>
                    <TableRow>
                      {headers.map((header) => (
                        <TableHeader
                          {...getHeaderProps({ header })}
                          key={header.key}
                        >
                          {header.header}
                        </TableHeader>
                      ))}
                    </TableRow>
                  </TableHead>
                  <TableBody>
                    {rows.length === 0 && (
                      <TableRow>
                        <TableCell colSpan={headers.length}>
                          {isLoading
                            ? "Loading..."
                            : loadFailed
                              ? "The MCP servers could not be loaded."
                              : "No MCP servers."}
                        </TableCell>
                      </TableRow>
                    )}
                    {rows.map((row) => {
                      const server = servers.find(({ name }) => name === row.id);
                      // Carbon updates its rows after the props change, so a removed server can still have a row.
                      if (!server) return null;
                      const { key, ...rowProps } = getRowProps({ row });
                      return (
                        <TableRow key={key} {...rowProps}>
                          {row.cells.map((cell) => (
                            <TableCell key={cell.id}>
                              {cell.info.header === "actions" ? (
                                <div className="mcp-servers__actions">
                                  <Button
                                    kind="ghost"
                                    renderIcon={Upload}
                                    hasIconOnly
                                    iconDescription={`Add ${server.name} to the router`}
                                    disabled={applying !== null}
                                    onClick={() => void apply(server.name)}
                                  />
                                  <Button
                                    kind="ghost"
                                    renderIcon={Edit}
                                    hasIconOnly
                                    iconDescription={`Edit ${server.name}`}
                                    onClick={() => setEditing(server)}
                                  />
                                  <Button
                                    kind="ghost"
                                    renderIcon={TrashCan}
                                    hasIconOnly
                                    iconDescription={`Remove ${server.name}`}
                                    onClick={() => setRemoving(server)}
                                  />
                                </div>
                              ) : (
                                cell.value
                              )}
                            </TableCell>
                          ))}
                        </TableRow>
                      );
                    })}
                  </TableBody>
                </Table>
              </div>
            </TableContainer>
          )}
        </DataTable>
      </div>
      {(isAdding || editing) && (
        <McpServerModal
          server={editing ?? undefined}
          onClose={() => {
            setIsAdding(false);
            setEditing(null);
          }}
          onSaved={() => {
            setIsAdding(false);
            setEditing(null);
            reload();
          }}
        />
      )}
      {removing && (
        <RemoveMcpServerModal
          name={removing.name}
          onClose={() => setRemoving(null)}
          onRemoved={() => {
            setRemoving(null);
            reload();
          }}
        />
      )}
    </div>
  );
}
