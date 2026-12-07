#[cfg(windows)]
pub fn detach_own_console() -> bool {
    use windows_sys::Win32::System::Console::{FreeConsole, GetConsoleProcessList};
    let mut processes = [0u32; 2];
    let attached = unsafe { GetConsoleProcessList(processes.as_mut_ptr(), 2) };
    attached == 1 && unsafe { FreeConsole() } != 0
}

#[cfg(not(windows))]
pub fn detach_own_console() -> bool {
    false
}
