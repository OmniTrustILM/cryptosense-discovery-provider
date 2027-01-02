---
sidebar_position: 2
---

# Deployment

The connector is one container with a PostgreSQL database. Prepare the database, the access to the image and the Secret, then deploy with Helm or with the Kubernetes Operator.

## Before you begin

You need:

- the platform in version 2.21.0 or later
- a namespace in Kubernetes; the examples use `ilm`
- a PostgreSQL server, version 14 or later, that the cluster can reach
- network access from the cluster to the API of Cryptosense Analyzer over HTTPS, without a proxy. By default, this is `analyzer.cryptosense.com`. If you host the Analyzer yourself, [allow its URL](configuration.md#use-a-self-hosted-analyzer)
- a user name and a token for the registry `hub.omnitrustregistry.com`. The image is in the [private repository](https://docs.otilm.com/docs/certificate-key/current-versions#private-repository), and access is given on request

## 1. Prepare the database

Create a user and a database, or use an existing one. The user must be allowed to create a schema:

```sql
CREATE USER cryptosense WITH PASSWORD '<DB_PASSWORD>';
CREATE DATABASE cryptosense OWNER cryptosense;
```

On its first start, the connector creates the schema `cryptosense` and its tables.

## 2. Give the cluster access to the image

Store the user name and the token of the registry in a Secret:

```bash
kubectl -n ilm create secret docker-registry ilm-registry \
  --docker-server=hub.omnitrustregistry.com \
  --docker-username='<USER>' --docker-password='<TOKEN>'
```

## 3. Create the Secret

The Secret holds the credentials of the database user:

```bash
kubectl -n ilm create secret generic cryptosense-discovery-provider-credentials \
  --from-literal=username=cryptosense \
  --from-literal=password='<DB_PASSWORD>'
```

## 4. Deploy the connector

| | [Helm](helm.md) | [Kubernetes Operator](operator.md) |
|---|---|---|
| You write | A values file | A `Connector` resource |
| Network access | You switch on a NetworkPolicy in the values | The operator creates a NetworkPolicy |
| Requires | Helm 3.8 or later | Kubernetes Operator 1.1.0 or later |

With Helm, you register the connector in the platform by hand, or let the chart do it. With the Kubernetes Operator, you register it by hand.

### As part of the platform chart

If you install the platform with its Helm chart, you can deploy the connector with it. The connector then uses the database of the platform, so you can skip steps 1 and 3. Its version is the one that the platform chart brings.

1. [Create the registry Secret](#2-give-the-cluster-access-to-the-image).
2. Add this to the values of the platform:

   ```yaml
   cryptosenseDiscoveryProvider:
     enabled: true
     image:
       pullSecrets:
         - ilm-registry
     networkPolicy:
       enabled: true
       ingress:
         - podSelector:
             matchLabels:
               app.kubernetes.io/name: platform-core
         - podSelector:
             matchLabels:
               app.kubernetes.io/component: test-connection
   ```

   The policy [restricts the network access](helm.md#2-restrict-network-access): it admits ILM Core and every pod in the namespace with the label `app.kubernetes.io/component: test-connection`, including the test pods of other connectors.

   **Platform chart 2.21.0 ignores `networkPolicy`**, because it installs a version of the connector before 1.5.0. With this platform chart, create a NetworkPolicy of your own before you continue. It must select the pods with the label `app.kubernetes.io/name: cryptosense-discovery-provider` and admit only these sources on port 8080:

   - ILM Core, with the label `app.kubernetes.io/name: platform-core`
   - the job that registers the connectors, which calls the connector in this version, with the label `batch.kubernetes.io/job-name: <PLATFORM_RELEASE>-register-connectors-job`; `<PLATFORM_RELEASE>` is the name of the Helm release of the platform
   - the pod that `helm test` starts, with the label `app.kubernetes.io/name: cryptosense-discovery-provider`

   For a self-hosted Analyzer, also set [`analyzer.allowedUrls`](configuration.md#use-a-self-hosted-analyzer) here. The setting needs version 1.5.0 of the connector or later. Earlier versions ignore it and call every URL.

3. Install or upgrade the platform.
4. In the platform, approve the connector `Cryptosense-Discovery-Provider`. If it does not exist, [register it](helm.md#5-register-the-connector).

## Sizing

<!-- ilm:sizing -->

Neither method sets resource requests by default. If your cluster needs them, request 100m CPU and 550M memory for each replica: with Helm in `image.resources`, with the Kubernetes Operator in `spec.resources`.
