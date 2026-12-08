Calcite
===========

A Minecraft: Java Edition server built from scratch in Rust. It plays exactly like vanilla, bugs included, and uses a lot less memory.

**Support and Project Discussion:**
- [Twitter](https://x.com/tinuxcommit) or contact@commonpowered.com

How To (Server Admins)
------
Calcite is one file you download and run, just like the vanilla server.

Download Calcite from our [downloads page](https://calcite.commonpowered.com/downloads.html), put it in your server folder and start it. Your vanilla world and settings work as they are.

    chmod +x calcite-server
    ./calcite-server nogui

On Windows, open `calcite-server.exe` and the server window appears.

* Setup guide, moving a world and hosting panels: [docs](https://calcite.commonpowered.com/docs.html)
* How it compares with vanilla, Paper and Fabric: [benchmarks](https://calcite.commonpowered.com/benchmarks.html)
* What's coming next: [roadmap](https://calcite.commonpowered.com/roadmap.html)

How To (Compiling From Source)
------
To compile Calcite, you need Linux, a recent stable Rust and an internet connection.

Clone this repo, run `tools/vanilla.sh` to download the vanilla server Calcite is built and tested against, then `cargo build --release -p calcite-server`. You can find the binary in `target/release`. Add `--features gui` to include the server window.

How To (Pull Request)
------
Calcite doesn't accept pull requests. Bug reports are welcome as issues.

Support Us
------
Thank you for considering it! Calcite is made by one person, and you can help on our [support page](https://calcite.commonpowered.com/support.html).
