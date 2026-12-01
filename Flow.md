```
llm-gateway/
├── pom.xml                         ← step 1
├── compose.yaml                    ← step 1
└── src/main/
    ├── resources/application.yml   ← step 1
    └── java/com/llmgateway/
        ├── LlmGatewayApplication.java   ← step 1
        ├── provider/        ← step 2 (our own model) + step 3 (ollama/)
        ├── api/             ← step 4 (controller, DTOs, errors)
        ├── chat/            ← step 4 (service)
        ├── config/          ← step 4 (Clock bean)
        ├── security/        ← step 5 (API keys)
        └── web/             ← step 6 (request logging)

```
