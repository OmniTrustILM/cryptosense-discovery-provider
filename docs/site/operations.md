---
sidebar_position: 4
---

# Operate the connector

## Read the log

This command shows the log of all replicas, with Helm and with the Kubernetes Operator:

```bash
kubectl -n ilm logs --selector app.kubernetes.io/name=cryptosense-discovery-provider --prefix --tail=-1
```

| Line in the log | Meaning |
|---|---|
| `Discovery initiated for the request with name <NAME>` | The discovery starts |
| `Discovery <NAME> has total of <N> certificates` | The connector has read all reports |
| `Discovery Completed. Name of the discovery is <NAME>` | The platform can collect the certificates |
| `Failed to discover Certificates: <REASON>` | The Analyzer did not return the certificates of a report. The connector stops the discovery. The platform still imports the reports that the connector read before |
| `Refused an Analyzer URL that is not in ANALYZER_ALLOWED_URLS` | The URL in the discovery is not [allowed](deployment/configuration.md#use-a-self-hosted-analyzer) |

The log does not contain the API key.

## Monitor the connector

| Path | Content |
|---|---|
| `/health/liveness`, `/health/readiness` | The probes of Kubernetes. They do not check the database or the Analyzer |
| `/v1/health` | Answers `ok` as long as the connector runs. It does not check the database or the Analyzer either |

Monitor the database separately. The connector has no metrics.

## Run several replicas

Several replicas can share one database:

- Helm: `replicaCount: 2`
- Kubernetes Operator: `spec.replicas: 2`

The chart creates no autoscaler.

One replica runs two discoveries at the same time. More discoveries wait. A discovery stays on the replica that accepted it.

## Restart the connector

A discovery that runs when its pod stops does not continue. It stays in progress in the platform, which marks it as `Warning` after six hours and as `Failed` after twelve hours by default. Before a restart or an upgrade, wait until the running discoveries have finished. If one was interrupted, create it again.

## Memory

A discovery keeps the certificates of all its reports in memory until it ends. The memory that a replica needs grows with the size of the discoveries that it runs at the same time, up to two. To need less, import single projects or reports instead of `ALL`.

The connector reads all certificates of a report in one answer. It cannot import a report if the answer is larger than 100 MB.

If the connector runs out of memory, raise the memory limit: with Helm in `image.resources.limits`, with the Kubernetes Operator in `spec.resources.limits`. By default, Java uses only a quarter of the limit for its heap. To give it more, set for example `-Xmx1g` in [`JAVA_OPTS`](deployment/configuration.md#set-a-variable-that-has-no-chart-value).

## Back up the database

The schema `cryptosense` holds the discoveries and copies of their certificates. The platform has imported the certificates of a finished discovery into its own inventory, so losing the schema does not remove them. You need a backup only to go back to an older version of the connector.

## Upgrade

1. Wait until the running discoveries have finished, and back up the database.
2. Read the notes for your version below.
3. Install the new version:
   - With the Kubernetes Operator, change `spec.image.tag` and apply the resource.
   - With the platform chart, upgrade the platform. It brings its own version of the connector.
   - With Helm, use the name and the values of your installation. If `values.yaml` sets `image.tag` or `image.digest`, remove them first. Otherwise the old image keeps running:

     ```bash
     helm upgrade cryptosense-discovery-provider \
       oci://hub.omnitrustregistry.com/ilm-helm/cryptosense-discovery-provider \
       --version <VERSION> --namespace ilm --values values.yaml --wait
     ```

4. Check that the pods run the new image:

   ```bash
   kubectl -n ilm get pods --selector app.kubernetes.io/name=cryptosense-discovery-provider \
     --output 'custom-columns=POD:.metadata.name,IMAGE:.spec.containers[*].image'
   ```

The connector updates its tables when it starts.

### Upgrade to 1.5.0

**If you use a self-hosted Analyzer, set its URL before you upgrade.** Since 1.5.0 the connector calls only the URLs in `ANALYZER_ALLOWED_URLS`, by default only `https://analyzer.cryptosense.com/api/v2`. Without your URL, every discovery with it is refused. See [Use a self-hosted Analyzer](deployment/configuration.md#use-a-self-hosted-analyzer).

Also check these changes:

| Change | What to do |
|---|---|
| The variable for the log level is `LOGGING_LEVEL_COM_OTILM`. `LOGGING_LEVEL_COM_CZERTAINLY` has no effect | The chart sets the new name. Change it in your own manifests |
| The optional properties file is `/etc/cryptosense-discovery-provider/cryptosense-discovery-provider.properties`. The connector no longer reads `/etc/czertainly-cryptosense-discovery/czertainly-cryptosense-discovery.properties` | Change the mount if you use this file |
| The metadata **Certificate ID** of new discoveries holds the ID in the Analyzer. Before, it held the URL | Adapt filters that use it |
| Helm chart: `replicaCount` takes effect. Before, `global.replicaCount` always replaced it | Check the value |
| Helm chart: the chart creates no autoscaler, so the `autoscaling` limits have no effect | If you run an autoscaler of your own, keep `autoscaling.enabled: true`: the chart then does not set the number of replicas, and `replicaCount` has no effect. Otherwise, remove the `autoscaling` block and set the number with `replicaCount` |
| Helm chart: `securityContext` takes effect. Before, it did nothing | If you set it, the pod and all its containers get the settings of the restricted Pod Security Standard, and a sidecar that runs as root does not start. Remove the value to keep the previous behavior |
