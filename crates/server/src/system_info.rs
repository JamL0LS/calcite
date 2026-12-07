use std::sync::OnceLock;
use std::time::{Duration, Instant};

const DEVELOPMENT_BUILD: &str = "development";

static STARTED: OnceLock<Instant> = OnceLock::new();

pub fn mark_start() {
    STARTED.get_or_init(Instant::now);
}

pub fn uptime() -> Duration {
    STARTED.get().map_or(Duration::ZERO, Instant::elapsed)
}

pub fn build() -> &'static str {
    option_env!("CALCITE_BUILD").unwrap_or(DEVELOPMENT_BUILD)
}

pub fn cores() -> usize {
    std::thread::available_parallelism().map_or(0, usize::from)
}

#[cfg(unix)]
mod platform {
    use std::fs;

    const OS_RELEASE: &str = "/etc/os-release";
    const KERNEL: &str = "/proc/sys/kernel/osrelease";
    const STATUS: &str = "/proc/self/status";
    #[cfg(feature = "gui")]
    const MEMINFO: &str = "/proc/meminfo";
    const HOSTNAME: &str = "/etc/hostname";
    const PRETTY_NAME: &str = "PRETTY_NAME=";
    const RESIDENT: &str = "VmRSS:";
    #[cfg(feature = "gui")]
    const TOTAL: &str = "MemTotal:";

    pub fn distribution() -> String {
        fs::read_to_string(OS_RELEASE)
            .ok()
            .and_then(|release| release.lines().find_map(|line| line.strip_prefix(PRETTY_NAME).map(|name| name.trim_matches('"').to_owned())))
            .unwrap_or_else(|| std::env::consts::OS.to_owned())
    }

    pub fn kernel() -> String {
        fs::read_to_string(KERNEL).ok().and_then(|text| text.lines().next().map(str::to_owned)).unwrap_or_default()
    }

    pub fn resident_kilobytes() -> u64 {
        kilobytes_field(STATUS, RESIDENT)
    }

    #[cfg(feature = "gui")]
    pub fn total_kilobytes() -> u64 {
        kilobytes_field(MEMINFO, TOTAL)
    }

    pub fn host_name() -> String {
        fs::read_to_string(HOSTNAME).map(|name| name.trim().to_owned()).unwrap_or_default()
    }

    fn kilobytes_field(file: &str, name: &str) -> u64 {
        fs::read_to_string(file)
            .ok()
            .and_then(|text| text.lines().find_map(|line| line.strip_prefix(name)?.split_whitespace().next()?.parse().ok()))
            .unwrap_or(0)
    }
}

#[cfg(windows)]
mod platform {
    use sysinfo::{ProcessRefreshKind, ProcessesToUpdate, System};

    const KILOBYTE: u64 = 1024;
    const WINDOWS: &str = "Windows";

    pub fn distribution() -> String {
        System::long_os_version().unwrap_or_else(|_| WINDOWS.to_owned())
    }

    pub fn kernel() -> String {
        System::kernel_version().unwrap_or_default()
    }

    pub fn resident_kilobytes() -> u64 {
        let (Ok(pid), Ok(mut system)) = (sysinfo::get_current_pid(), System::new()) else { return 0 };
        system.refresh_processes_specifics(ProcessesToUpdate::Some(&[pid]), true, ProcessRefreshKind::nothing().with_memory());
        system.process(pid).map_or(0, |process| process.memory() / KILOBYTE)
    }

    #[cfg(feature = "gui")]
    pub fn total_kilobytes() -> u64 {
        let Ok(mut system) = System::new() else { return 0 };
        system.refresh_memory_specifics(sysinfo::MemoryRefreshKind::nothing().with_ram());
        system.total_memory() / KILOBYTE
    }

    pub fn host_name() -> String {
        System::host_name().unwrap_or_default()
    }
}

pub use platform::{distribution, host_name, kernel, resident_kilobytes};
#[cfg(feature = "gui")]
pub use platform::total_kilobytes;
