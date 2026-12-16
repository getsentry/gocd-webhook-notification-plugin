# WebHook Notification

Ping a webhook with status updates from GoCD.

## Usage

Place the release jar file into the `plugins/external/` directory.

Start the server and add your webhooks by going to `Admin > Plugins` and
clicking the cog for `WebHook Notifier`.

![Plugin Details in GoCD](docs/plugin-details.png)

From there you can enter one or more webhooks seperated by new lines.

![Plugin Details in GoCD](docs/plugin-settings.png)

To deploy the list with the server instead, write the same newline-separated
value to a file and set `GOCD_WEBHOOK_NOTIFIER_WEBHOOKS_FILE` on the GoCD
server to its path. When that's set, the file replaces the webhooks in the
plugin settings. The plugin reads it for every notification. If the file is
missing, unreadable, or blank, it uses the plugin settings instead.

## Development

`mise.toml` pins Java and Gradle, and `mise.lock` records their checksums.
Run `mise run setup` to install them.

### Building the code base

To build the jar into `build/libs/`, run `mise run build`.

### Tests

`mise run test`

### Release

Run the create release action.
