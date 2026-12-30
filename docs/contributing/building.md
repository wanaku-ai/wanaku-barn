---
title: Build Wanaku Barn from source
description: Build the Wanaku CLI, the Barn backend, the Wanaku Operator, and the Admin UI plugins from source with Maven, including native CLI builds.
---

# Build Wanaku Barn from source

## Overview

This page shows how to build the Barn components from source: the Wanaku CLI, the Barn backend, the Wanaku Operator, and the Admin UI plugins.

## Prerequisites

- Java 21 or later
- [Apache Maven](https://maven.apache.org) 3.x is required to build and package the project.
- For (experimental) native CLI builds, please follow the [Quarkus instructions on how to set up your environment](https://quarkus.io/guides/building-native-image).

### Building the Project

To build all the Barn components, run:

```shell
mvn verify
```

This command will compile, test, and verify the project.

To package it into a distributable format (i.e.: tarballs), run:

```shell
mvn -Pdist clean package
```

## Building with Native CLI Support

To build only the native CLI and its dependencies, run:

```shell
mvn -DskipTests -Dnative -pl apps/wanaku-cli -am clean package
```

To build all modules, with the two CLI tools as native executables (the backend, with its Admin UI, and the operator are still built for the JVM), run:

```shell
mvn -Pnative clean package
```

## Native build tips

The project comes with rudimentary automation for native builds for development purposes. For instance, you can install the CLI
into your `$HOME/bin/` directory by running:

```shell
eval $(make prepare)
make cli-native
make install-cli
```

To install both native CLI tools, run `make tools-native` and then `make install`.

See [PATH Configuration](../cli/install.md#path-configuration) if `$HOME/bin` is not on your default `PATH`.

## Building with the containers

```shell
mvn -Pdist -Dquarkus.container-image.build=true -Dquarkus.container-image.push=true clean package
```
