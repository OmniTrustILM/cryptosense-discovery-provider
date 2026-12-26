# Postman collection

Try the API of the connector by hand, without the platform: list the projects and reports of an Analyzer, run a discovery, read its certificates and delete it.

| File | Content |
|---|---|
| `cryptosense-discovery-provider.postman_collection.json` | The requests, in four folders |
| `cryptosense-discovery-provider.postman_environment.json` | The variables, with test values only |

Run the commands below in the root of this repository.

## 1. Start a database, an Analyzer and the connector

```sh
docker network create cryptosense
```

```sh
docker run -d --rm --name cryptosense-db --network cryptosense \
  -e POSTGRES_DB=cryptosense -e POSTGRES_USER=cryptosense -e POSTGRES_PASSWORD=local-test \
  postgres:18-alpine
```

This small web server stands in for Cryptosense Analyzer. It answers with the sample projects, reports and certificates of the tests:

```sh
docker run -d --rm --name cryptosense-analyzer --network cryptosense \
  -v "$PWD/src/test/resources/analyzer:/data:ro" python:3-alpine python -u -c '
import time
from http.server import BaseHTTPRequestHandler, HTTPServer
class Analyzer(BaseHTTPRequestHandler):
    def do_POST(self):
        query = self.rfile.read(int(self.headers["Content-Length"])).decode()
        name = "certificates" if "certificates {" in query else "reports" if "reports {" in query else "projects"
        time.sleep(1)
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.end_headers()
        with open(f"/data/{name}.json", "rb") as answer:
            self.wfile.write(answer.read())
HTTPServer(("", 9000), Analyzer).serve_forever()'
```

The image of the connector is private, so build it from this repository:

```sh
docker build -t cryptosense-discovery-provider:local .
```

```sh
docker run -d --name cryptosense-connector --network cryptosense --restart on-failure \
  -p 127.0.0.1:8080:8080 \
  -e JDBC_URL=jdbc:postgresql://cryptosense-db:5432/cryptosense \
  -e JDBC_USERNAME=cryptosense -e JDBC_PASSWORD=local-test \
  -e ANALYZER_ALLOWED_URLS=http://cryptosense-analyzer:9000/api/v2 \
  cryptosense-discovery-provider:local
```

The connector listens on `http://localhost:8080` after a few seconds. The database is lost when its container stops.

## 2. Set the variables

Import both files into Postman and select the environment. The defaults work for the containers above.

| Variable | Purpose |
|---|---|
| `connectorUrl` | Address of the connector |
| `analyzerUrl` | API of the Analyzer, as the connector sees it. It must be in `ANALYZER_ALLOWED_URLS` |
| `apiKey` | API key of the Analyzer. The stand-in accepts every value |

The requests set the other variables.

To use a real Analyzer, start the connector with its URL in `ANALYZER_ALLOWED_URLS`, and set `analyzerUrl` and `apiKey`. Do not commit the environment with your API key.

## 3. Run the requests

Run the folders in order:

1. **Connector:** functions, health and attributes, and a URL that the connector refuses.
2. **Projects and reports:** lists the projects, and selects the first project and its first report.
3. **Discovery:** imports the selected report. **Get the result** repeats itself until the discovery has finished when you run the collection. If you send the requests one by one, send it again.
4. **Clean up:** deletes the discovery.

To run everything from the command line, use [newman](https://github.com/postmanlabs/newman):

```sh
npx newman run docs/postman/cryptosense-discovery-provider.postman_collection.json \
  -e docs/postman/cryptosense-discovery-provider.postman_environment.json
```

## 4. Stop the containers

```sh
docker rm -f cryptosense-connector cryptosense-analyzer cryptosense-db
```

```sh
docker network rm cryptosense
```
