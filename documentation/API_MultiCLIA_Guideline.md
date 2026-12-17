# API keys

Two tools use an API key. Everything else in MultiCLIA, including the AI assistant, works without keys.

| Key | Tool | Without it |
|---|---|---|
| `OPEN_WEATHER_API_KEY` | `weather.city` | Weather says the key is not set |
| `DEEPL_API_KEY` | `translate.text` | Translation uses your local AI model, if one is connected |

## Where keys go

Put the keys into a file named `.env` in the folder you start MultiCLIA from:

```
OPEN_WEATHER_API_KEY=your-key
DEEPL_API_KEY=your-key
```

In MultiCLIA, open `settings` and type `api` to see which keys it found. Keep `.env` out of git: this repository already ignores it.

## OpenWeather

1. Sign up at [openweathermap.org](https://openweathermap.org).
2. Open **API keys** in your account and copy the default key, or create a new one.
3. Add it to `.env` and try `weather.city London`.

A new key can take a few hours to start working. Until then OpenWeather rejects it, and MultiCLIA says so.

## DeepL

1. Sign up at [deepl.com/pro-api](https://www.deepl.com/pro-api). The free plan is enough.
2. Copy the key from your account.
3. Add it to `.env` and try `translate.text "good morning" DE`.

## AI models

The AI assistant needs no key. It runs a command-line tool you are already signed in to, such as `claude -p`, or talks to a local Ollama server. See the [AI section of the README](../README.md#ai).
