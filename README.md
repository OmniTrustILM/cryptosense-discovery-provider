# Cryptosense Discovery Provider

> This repository is part of the commercial open-source project ILM. You can find more information about the project at the [ILM](https://github.com/OmniTrustILM/ilm) repository, including the contribution guide.

Cryptosense Discovery Provider `Connector` is the implementation of the following `Function Groups` and `Kinds`:

| Function Group       | Kind          |
|----------------------|---------------|
| `Discovery Provider` | `Cryptosense` |

It is compatible with the `Discovery Provider` interface. The connector reads the certificates that Cryptosense Analyzer found in applications, networks, file systems, containers and hardware security modules, and hands them to ILM, which adds them to the certificate inventory.

## Database requirements

Cryptosense Discovery Provider `Connector` requires a PostgreSQL database to store the discoveries and their certificates.

## Interfaces

Cryptosense Discovery Provider implements the `Discovery Provider` interfaces. To learn more about the interfaces and end points, refer to the [Interfaces](https://github.com/OmniTrustILM/interfaces).

For more information, please refer to the [documentation](https://docs.otilm.com).

## Docker container

Cryptosense Discovery Provider `Connector` is provided as a Docker container. Use the `hub.omnitrustregistry.com/ilm-private/cryptosense-discovery-provider:tagname` to pull the required image from the private repository. The [configuration reference](docs/site/deployment/configuration.md) lists its environment variables.

## Documentation and deployment

| Path | Contents |
|---|---|
| [`docs/site`](docs/site/overview.md) | User documentation: overview, deployment, integration guide, operation and troubleshooting |
| [`docs/postman`](docs/postman/README.md) | Postman collection to try the API of a locally running connector |
| [`deploy/charts/cryptosense-discovery-provider`](deploy/charts/cryptosense-discovery-provider/README.md) | Helm chart |
| [`deploy/operator`](deploy/operator/README.md) | `Connector` resource for the ILM operator |
| [`connector.yaml`](connector.yaml) | Connector descriptor |
