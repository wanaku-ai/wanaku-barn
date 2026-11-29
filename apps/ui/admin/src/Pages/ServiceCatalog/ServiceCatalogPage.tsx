import React, {useCallback, useEffect, useState} from "react";
import {Loading, Tab, TabList, TabPanel, TabPanels, Tabs, ToastNotification} from "@carbon/react";
import {ServiceCatalogCards} from "./ServiceCatalogCards";
import {ServiceTemplateCards} from "./ServiceTemplateCards";
import {useServiceCatalog} from "../../hooks/api/use-service-catalog";
import {useServiceTemplate} from "../../hooks/api/use-service-template";
import {isPluginMode} from "../../plugin-host";
import type {ServiceCatalogDetail, ServiceCatalogSummary, ServiceTemplateSummary} from "./types";
import "./ServiceCatalogPage.scss";

export const ServiceCatalogPage: React.FC = () => {
  const [catalogs, setCatalogs] = useState<ServiceCatalogSummary[]>([]);
  const [templates, setTemplates] = useState<ServiceTemplateSummary[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [isLoadingTemplates, setIsLoadingTemplates] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);
  const { listServiceCatalogs, getServiceCatalog, removeServiceCatalog } = useServiceCatalog();
  const { listServiceTemplates } = useServiceTemplate();

  const fetchCatalogs = useCallback(
    async (search?: string) => {
      try {
        const result = await listServiceCatalogs(search);
        const body = result.data as { data: ServiceCatalogSummary[] };
        setCatalogs(body.data || []);
        setIsLoading(false);
      } catch {
        setErrorMessage("Failed to load service catalogs");
        setIsLoading(false);
      }
    },
    [listServiceCatalogs]
  );

  const fetchTemplates = useCallback(
    async (search?: string) => {
      try {
        const result = await listServiceTemplates(search);
        const body = result.data as { data: ServiceTemplateSummary[] };
        setTemplates(body.data || []);
        setIsLoadingTemplates(false);
      } catch {
        setErrorMessage("Failed to load service templates");
        setIsLoadingTemplates(false);
      }
    },
    [listServiceTemplates]
  );

  useEffect(() => {
    fetchCatalogs();
  }, [fetchCatalogs]);

  useEffect(() => {
    if (errorMessage) {
      const timer = setTimeout(() => setErrorMessage(null), 10000);
      return () => clearTimeout(timer);
    }
  }, [errorMessage]);

  useEffect(() => {
    if (successMessage) {
      const timer = setTimeout(() => setSuccessMessage(null), 5000);
      return () => clearTimeout(timer);
    }
  }, [successMessage]);

  const handleDelete = async (name: string) => {
    try {
      await removeServiceCatalog(name);
      setSuccessMessage(`Service catalog '${name}' deleted successfully`);
      fetchCatalogs();
    } catch {
      setErrorMessage(`Failed to delete service catalog '${name}'`);
    }
  };

  const handleSearch = (search: string) => {
    fetchCatalogs(search || undefined);
  };

  const handleTemplateSearch = (search: string) => {
    fetchTemplates(search || undefined);
  };

  const handleGetDetail = async (name: string): Promise<ServiceCatalogDetail | null> => {
    try {
      const result = await getServiceCatalog(name);
      const body = result.data as { data: ServiceCatalogDetail };
      return body.data;
    } catch (error) {
      console.error("Error fetching catalog detail:", error);
      return null;
    }
  };

  const handleInstantiateSuccess = (templateName: string) => {
    setSuccessMessage(`Service catalog created successfully from template '${templateName}'`);
    fetchCatalogs();
  };

  return (
    <div className="service-catalog-page">
      {errorMessage && (
        <ToastNotification
          kind="error"
          title="Error"
          subtitle={errorMessage}
          onCloseButtonClick={() => setErrorMessage(null)}
          timeout={10000}
          style={{ float: "right" }}
        />
      )}
      {successMessage && (
        <ToastNotification
          kind="success"
          title="Success"
          subtitle={successMessage}
          onCloseButtonClick={() => setSuccessMessage(null)}
          timeout={5000}
          style={{ float: "right" }}
        />
      )}
      <h1 className="title">Service Catalog</h1>
      <p className="description">
        View and manage deployed service catalogs and service templates.
        {/* The plugin host has no navigation between plugin pages */}
        {!isPluginMode() && <> <a href="#/change-history?type=service_catalog">View the change history</a></>}
      </p>
      {/* Templates are fetched the first time their tab is opened */}
      <Tabs onChange={({selectedIndex}) => {
        if (selectedIndex === 1 && isLoadingTemplates) fetchTemplates();
      }}>
        <TabList aria-label="Service catalog tabs">
          <Tab>Service Catalogs</Tab>
          <Tab>Service Templates</Tab>
        </TabList>
        <TabPanels>
          <TabPanel>
            {isLoading ? (
              <Loading withOverlay={false} description="Loading service catalogs" />
            ) : (
              <ServiceCatalogCards
                catalogs={catalogs}
                onDelete={handleDelete}
                onSearch={handleSearch}
                getDetail={handleGetDetail}
              />
            )}
          </TabPanel>
          <TabPanel>
            {isLoadingTemplates ? (
              <Loading withOverlay={false} description="Loading service templates" />
            ) : (
              <ServiceTemplateCards
                templates={templates}
                onSearch={handleTemplateSearch}
                onInstantiateSuccess={handleInstantiateSuccess}
              />
            )}
          </TabPanel>
        </TabPanels>
      </Tabs>
    </div>
  );
};
