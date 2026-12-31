GRAAL_VERSION?=21.0.2-graalce

HOST?=localhost
API_ENDPOINT?=http://$(HOST):8080

mkfile_path := $(abspath $(lastword $(MAKEFILE_LIST)))
mkfile_dir := $(dir $(mkfile_path))
MVN ?= $(mkfile_dir)mvnw
# Read the version from the POM (source of truth); version.txt is a Maven build artifact.
# Lazy and memoized: Maven runs once, only for the targets that need the version, and an empty result is an error.
WANAKU_VERSION = $(eval WANAKU_VERSION := $(shell $(MVN) -q -DforceStdout -Dexpression=project.version -f $(mkfile_dir)pom.xml help:evaluate 2>/dev/null))$(or $(WANAKU_VERSION),$(error Could not determine the project version from $(mkfile_dir)pom.xml))
# No recipe reads it from the environment; exporting it would force the Maven call on every target
unexport WANAKU_VERSION
WANAKU_CLI_CMD:= java -jar $(mkfile_dir)/apps/wanaku-cli/target/quarkus-app/quarkus-run.jar
WANAKU_LOCAL_CONFIG_DIR:=$(HOME)/Sync/Data/util/devel/wanaku
WANAKU_SERVER_PLUGINS_DIR ?= $(HOME)/.wanaku/server/plugins
WANAKU_SERVER_CONFIG_DIR ?= $(abspath $(WANAKU_SERVER_PLUGINS_DIR)/..)
WANAKU_BARN_DEV_PORT ?= 8180
WANAKU_BARN_DEV_URL := http://localhost:$(WANAKU_BARN_DEV_PORT)

.DEFAULT_GOAL := help

help:  ## Display this help
	@awk 'BEGIN {FS = ":.*##"; printf "\nUsage:\n  make \033[36m<target>\033[0m\n"} /^[0-9A-Za-z_%-]+:.*?##/ { printf "  \033[36m%-30s\033[0m %s\n", $$1, $$2 } /^##@/ { printf "\n\033[1m%s\033[0m\n", substr($$0, 5) } ' $(MAKEFILE_LIST)
	@echo
	@echo "Make sure to adjust your environment to use Graal. For instance, run \"sdk use $(GRAAL_VERSION)\""

##@ Native CLI

prepare:  ## Print the GraalVM switch command
	@echo sdk use java ${GRAAL_VERSION}

cli-native:  ## Build only the native Wanaku CLI and its dependencies with GraalVM
	GRAALVM_HOME="$(or $(GRAALVM_HOME),$(JAVA_HOME))" $(MVN) -DskipTests -Dnative -pl apps/wanaku-cli -am clean package

keycloak-admin-native:  ## Build only the native Keycloak admin CLI and its dependencies with GraalVM
	GRAALVM_HOME="$(or $(GRAALVM_HOME),$(JAVA_HOME))" $(MVN) -DskipTests -Dnative -pl apps/wanaku-keycloak-admin -am clean package

tools-native:  ## Build all native CLI tools with GraalVM
	GRAALVM_HOME="$(or $(GRAALVM_HOME),$(JAVA_HOME))" $(MVN) -DskipTests -Dnative -pl apps/wanaku-cli,apps/wanaku-keycloak-admin -am clean package

dist-native:  ## Build the native distribution for all modules with GraalVM
	GRAALVM_HOME="$(or $(GRAALVM_HOME),$(JAVA_HOME))" $(MVN) -Pdist -Dnative clean package

install-cli:  ## Install the native CLI binary into ~/bin
	mkdir -p $(HOME)/bin
	install -m755 apps/wanaku-cli/target/wanaku-cli-$(WANAKU_VERSION)-runner $(HOME)/bin/wanaku
	ln -sf $(HOME)/bin/wanaku $(HOME)/bin/wk

install-keycloak-admin:  ## Install the native Keycloak admin CLI binary into ~/bin
	mkdir -p $(HOME)/bin
	install -m755 apps/wanaku-keycloak-admin/target/wanaku-keycloak-admin-$(WANAKU_VERSION)-runner $(HOME)/bin/wanaku-keycloak-admin

install: install-cli install-keycloak-admin  ## Install the native CLI and Keycloak admin CLI binaries into ~/bin

##@ Backend

backend-dev:  ## Run the Barn backend in dev mode (logs in apps/wanaku-barn-backend/target/logs/wanaku.log)
	$(MVN) -q -DskipTests -pl :core-util,:core-services-api,:core-mcp-client -am install
	cd apps/wanaku-barn-backend && $(MVN) -DskipUI=true -Dquarkus.analytics.disabled=true -Dquarkus.http.port=$(WANAKU_BARN_DEV_PORT) quarkus:dev

##@ Dev plugins

dev-plugins: dev-plugins-barn dev-plugins-debugger dev-plugins-topology  ## Build all UI plugins and install them into WANAKU_SERVER_PLUGINS_DIR

dev-plugins-barn:  ## Build the Wanaku Barn UI plugin, install it, and replace plugins-config.json with its dev service URL (backup existing first)
	cd apps/ui/admin && yarn build:plugin
	$(MAKE) install-plugin ID=wanaku-barn SRC=apps/ui/admin/plugin-dist
	mkdir -p $(WANAKU_SERVER_CONFIG_DIR)
	@test -f $(WANAKU_SERVER_CONFIG_DIR)/plugins-config.json && cp $(WANAKU_SERVER_CONFIG_DIR)/plugins-config.json $(WANAKU_SERVER_CONFIG_DIR)/plugins-config.json.bak || true
	printf '{\n  "wanaku-barn": {\n    "wanaku-barn-api": {\n      "target": "%s"\n    }\n  }\n}\n' '$(WANAKU_BARN_DEV_URL)' > $(WANAKU_SERVER_CONFIG_DIR)/plugins-config.json

dev-plugins-debugger:  ## Build the Deployment Debugger plugin and install it into WANAKU_SERVER_PLUGINS_DIR
	cd apps/ui/debugger && yarn build:plugin
	$(MAKE) install-plugin ID=wanaku-debugger SRC=apps/ui/debugger/plugin-dist

dev-plugins-topology:  ## Build the Topology plugin and install it into WANAKU_SERVER_PLUGINS_DIR
	cd apps/ui/topology && yarn build:plugin
	$(MAKE) install-plugin ID=wanaku-topology SRC=apps/ui/topology/plugin-dist

# Copy the plugin files, then stamp the installed manifest version from the POM.
install-plugin:
	@test -n "$(ID)" && test -d "$(SRC)" || { echo "Usage: make install-plugin ID=<plugin-id> SRC=<existing directory>" >&2; exit 2; }
	rm -rf $(WANAKU_SERVER_PLUGINS_DIR)/$(ID)
	mkdir -p $(WANAKU_SERVER_PLUGINS_DIR)/$(ID)
	cp -r $(SRC)/. $(WANAKU_SERVER_PLUGINS_DIR)/$(ID)/
	sed -E 's/^([[:space:]]*"version":[[:space:]]*)"[^"]*"/\1"$(WANAKU_VERSION)"/' $(WANAKU_SERVER_PLUGINS_DIR)/$(ID)/plugin.json > $(WANAKU_SERVER_PLUGINS_DIR)/$(ID)/plugin.json.tmp && mv $(WANAKU_SERVER_PLUGINS_DIR)/$(ID)/plugin.json.tmp $(WANAKU_SERVER_PLUGINS_DIR)/$(ID)/plugin.json

##@ Test data

load-meta:  ## Register the meta tools that list tools and resources
	$(WANAKU_CLI_CMD) tools add -n "wanaku-tools-list" --description "List tools available on the Wanaku MCP router" --uri "http://localhost:8080/api/v1/tools/list" --type http
	$(WANAKU_CLI_CMD) tools add -n "wanaku-resources-list" --description "List resources available on the Wanaku MCP router" --uri "http://localhost:8080/api/v1/resources/list" --type http

test-resources:  ## Expose the sample file and directory resources
	$(WANAKU_CLI_CMD) resources expose --host $(API_ENDPOINT) --location=$(mkfile_dir)/tests/data/files/wanaku.txt --mimeType=text/plain --description="Sample resource added via CLI" --name="sample-file" --type=file
	$(WANAKU_CLI_CMD) resources expose --host $(API_ENDPOINT) --location=$(mkfile_dir)./tests/data/files --mimeType=text/plain --description="Sample resource dir added via CLI" --name="sample-dir" --type=file

test-tools-http-ns1:  ## Add the HTTP test tools to the restricted namespace
	$(WANAKU_CLI_CMD) tools add --host $(API_ENDPOINT) -n "meow-facts-ns1" --namespace "restricted" --description "Retrieve random facts about cats" --uri "https://meowfacts.herokuapp.com?count={count or 1}" --type http --property "count:int,The count of facts to retrieve" --required count
	$(WANAKU_CLI_CMD) tools add --host $(API_ENDPOINT) -n "dog-facts-ns1" --namespace "restricted" --description "Retrieve random facts about dogs" --uri "https://dogapi.dog/api/v2/facts?limit={count or 1}" --type http  --property "count:int,The count of facts to retrieve" --required count

test-tools-http:  ## Add the HTTP test tools
	$(WANAKU_CLI_CMD) tools add --host $(API_ENDPOINT) -n "meow-facts" --description "Retrieve random facts about cats" --uri "https://meowfacts.herokuapp.com?count={count or 1}" --type http --property "count:int,The count of facts to retrieve" --required count
	$(WANAKU_CLI_CMD) tools add --host $(API_ENDPOINT) -n "dog-facts" --description "Retrieve random facts about dogs" --uri "https://dogapi.dog/api/v2/facts?limit={count or 1}" --type http  --property "count:int,The count of facts to retrieve" --required count

test-tools: test-tools-http  ## Add the HTTP, Camel, Tavily and exec test tools
	$(WANAKU_CLI_CMD) tools add --host $(API_ENDPOINT) -n "camel-rider-quote-generator" --description "Generate a random quote from a Camel rider" --uri "file://$(mkfile_dir)/tests/data/routes/camel-route/hello-quote.camel.yaml" --type camel-yaml
	$(WANAKU_CLI_CMD) tools add --host $(API_ENDPOINT) -n "tavily-search" --description "Search on the internet using Tavily" --uri "tavily://search" --type tavily --configuration-from-file $(WANAKU_LOCAL_CONFIG_DIR)/tavily-configuration.properties --secrets-from-file $(WANAKU_LOCAL_CONFIG_DIR)/tavily-secrets.properties
	$(WANAKU_CLI_CMD) tools add --host $(API_ENDPOINT) -n "laptop-order" --description "Use the request system to order a new laptop" --uri "$(HOME)/.jbang/bin/camel run --max-messages=1 $(mkfile_dir)/tests/data/routes/camel-route/camel-jbang-quote.camel.yaml" --type exec

clean-http-test-tools:  ## Remove the HTTP test tools
	$(WANAKU_CLI_CMD) tools remove --name "meow-facts"
	$(WANAKU_CLI_CMD) tools remove --name "dog-facts"

clean-test-tools: clean-http-test-tools  ## Remove all test tools
	$(WANAKU_CLI_CMD) tools remove --name "camel-rider-quote-generator"
	$(WANAKU_CLI_CMD) tools remove --name "tavily-search"
	$(WANAKU_CLI_CMD) tools remove --name "laptop-order"

clean-test-resources:  ## Remove the sample resources
	$(WANAKU_CLI_CMD) resources remove --name "sample-file"
	$(WANAKU_CLI_CMD) resources remove --name "sample-dir"

clean-data: clean-test-resources clean-test-tools  ## Remove all test data and list what remains
	$(WANAKU_CLI_CMD) resources list
	$(WANAKU_CLI_CMD) tools list

load-test: test-resources test-tools  ## Add the test data and list the registered resources and tools
	$(WANAKU_CLI_CMD) targets resources list
	$(WANAKU_CLI_CMD) targets tools list

##@ Release

early-builds:  ## Trigger the early-access workflow for the current branch
	gh workflow run early-access --ref $$(git rev-parse --abbrev-ref HEAD) -f currentDevelopmentVersion=$(WANAKU_VERSION)

##@ OLM

# OLM bundle targets (see docs/operate/operator-olm.md): olm-bundle, olm-validate, olm-bundle-image,
# olm-minikube-up, olm-minikube-smoke, olm-minikube-down, olm-crc-up, olm-crc-smoke, olm-crc-down
olm-%:  ## Run an OLM target from apps/wanaku-operator/olm/Makefile (for example olm-bundle)
	$(MAKE) -C apps/wanaku-operator/olm MVN="$(MVN)" $*
