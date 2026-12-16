# WebHook Notification

Ping a webhook with status updates from GoCD.

## Usage

Place the release jar file into the `plugins/external/` directory.

Start the server and add your webhooks by going to `Admin > Plugins` and
clicking the cog for `WebHook Notifier`.

![Plugin Details in GoCD](docs/plugin-details.png)

From there you can enter one or more webhooks seperated by new lines.

![Plugin Details in GoCD](docs/plugin-settings.png)

## Development

`mise.toml` pins Java and Gradle, and `mise.lock` records their checksums.
Run `mise run setup` to install them.

### Building the code base

To build the jar into `build/libs/`, run `mise run build`.

### Tests

`mise run test`

### Release

Run the create release action.
