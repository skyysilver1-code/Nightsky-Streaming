//! Nightsky: a steering wheel made of the touch screen's wheel page, as a USB HID joystick the
//! host attaches like any forwarded device. The PC then has a wheel with separate steering, gas
//! and brake axes of 16 bits instead of a gamepad's stick and triggers.
//!
//! The axes are laid out as sim wheels have them: steering on X, gas on Z, brake on Rz, each
//! 0 to 65535 with the pedals at 0 when released. GTA VI's Wheel Bridge mod takes a wheel by its
//! USB vendor and reads that vendor's (MOZA's) pedals this way, so the vendor is MOZA's and the
//! product one that no driver claims. The names say what it is.

use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Arc, Condvar, Mutex, MutexGuard, PoisonError};
use std::time::Duration;

use rubylight_protocol::usbip as wire;

use super::blocking::{Blocking, BlockingDevice};
use super::server::{Direction, Reply, Transfer};

pub const VENDOR: u16 = 0x346e;
pub const PRODUCT: u16 = 0x4e53;
/// No bus of this device's own has this many.
pub const BUSID: &str = "99-1";
pub const MANUFACTURER: &str = "Nightsky";
pub const PRODUCT_NAME: &str = "Nightsky Steering Wheel";

/// The steering in the middle.
pub const CENTER: u16 = 0x8000;
const REPORT_BYTES: usize = 8;
const ENDPOINT: u8 = 1;
/// How long a waiting report sleeps before it looks at its cancel flag again.
const SLICE: Duration = Duration::from_millis(100);
/// Between two reports: Linux smooths a joystick's small steps over the reports that follow, so
/// a position is reported a few times more.
const REPEAT_AFTER: Duration = Duration::from_millis(8);
const REPEATS: u8 = 12;

/// Joystick: X, Z and Rz of 16 bits, then 16 buttons. The buttons stay up, as the gamepad sends
/// them; without any, Linux would not take the device for a joystick.
pub const REPORT_DESCRIPTOR: [u8; 40] = [
    0x05, 0x01, // Usage Page (Generic Desktop)
    0x09, 0x04, // Usage (Joystick)
    0xa1, 0x01, // Collection (Application)
    0x15, 0x00, //   Logical Minimum (0)
    0x27, 0xff, 0xff, 0x00, 0x00, //   Logical Maximum (65535)
    0x75, 0x10, //   Report Size (16)
    0x95, 0x03, //   Report Count (3)
    0x09, 0x30, //   Usage (X)
    0x09, 0x32, //   Usage (Z)
    0x09, 0x35, //   Usage (Rz)
    0x81, 0x02, //   Input (Data, Variable, Absolute)
    0x05, 0x09, //   Usage Page (Button)
    0x19, 0x01, //   Usage Minimum (1)
    0x29, 0x10, //   Usage Maximum (16)
    0x25, 0x01, //   Logical Maximum (1)
    0x75, 0x01, //   Report Size (1)
    0x95, 0x10, //   Report Count (16)
    0x81, 0x02, //   Input (Data, Variable, Absolute)
    0xc0, //       End Collection
];

const DEVICE_DESCRIPTOR: [u8; 18] = [
    18,
    1,
    0x00,
    0x02,
    0,
    0,
    0,
    64,
    VENDOR as u8,
    (VENDOR >> 8) as u8,
    PRODUCT as u8,
    (PRODUCT >> 8) as u8,
    0x00,
    0x01,
    1,
    2,
    0,
    1,
];

const HID_DESCRIPTOR: [u8; 9] = [
    9,
    0x21,
    0x11,
    0x01,
    0,
    1,
    0x22,
    REPORT_DESCRIPTOR.len() as u8,
    0,
];

/// One configuration, one HID interface with one interrupt IN endpoint.
fn configuration_descriptor() -> Vec<u8> {
    let mut out = vec![9, 2, 34, 0, 1, 1, 0, 0x80, 50];
    out.extend_from_slice(&[9, 4, 0, 0, 1, 3, 0, 0, 0]);
    out.extend_from_slice(&HID_DESCRIPTOR);
    out.extend_from_slice(&[7, 5, 0x80 | ENDPOINT, 3, REPORT_BYTES as u8, 0, 4]);
    out
}

fn string_descriptor(text: &str) -> Vec<u8> {
    let mut out = vec![0, 3];
    for unit in text.encode_utf16() {
        out.extend_from_slice(&unit.to_le_bytes());
    }
    out[0] = out.len() as u8;
    out
}

struct State {
    /// Steering, gas and brake as they go into a report.
    axes: [u16; 3],
    /// The reports still due for `axes`.
    due: u8,
    configuration: u8,
    closed: bool,
}

struct Shared {
    state: Mutex<State>,
    changed: Condvar,
}

impl Shared {
    fn state(&self) -> MutexGuard<'_, State> {
        self.state.lock().unwrap_or_else(PoisonError::into_inner)
    }
}

/// The wheel. Clones share it: one turns it while the forwarder serves another.
#[derive(Clone)]
pub struct Wheel {
    shared: Arc<Shared>,
}

impl Default for Wheel {
    fn default() -> Self {
        Self::new()
    }
}

impl Wheel {
    /// A wheel in the middle with both pedals up.
    pub fn new() -> Self {
        Self {
            shared: Arc::new(Shared {
                state: Mutex::new(State {
                    axes: [CENTER, 0, 0],
                    due: REPEATS,
                    configuration: 0,
                    closed: false,
                }),
                changed: Condvar::new(),
            }),
        }
    }

    /// The device to attach.
    pub fn device(&self) -> Blocking<Wheel> {
        Blocking::new(self.clone())
    }

    /// Turns the wheel (0 full left, [`CENTER`], 65535 full right) and presses the pedals
    /// (0 up, 65535 down). The next report has the newest position; none is queued.
    pub fn turn(&self, steering: u16, gas: u16, brake: u16) {
        let mut state = self.shared.state();
        let axes = [steering, gas, brake];
        if state.axes != axes {
            state.axes = axes;
            state.due = REPEATS;
            self.shared.changed.notify_all();
        }
    }

    fn report(axes: [u16; 3]) -> Vec<u8> {
        let mut out = vec![0; REPORT_BYTES];
        for (at, axis) in axes.iter().enumerate() {
            out[2 * at..2 * at + 2].copy_from_slice(&axis.to_le_bytes());
        }
        out
    }

    /// The next report: at once after a change, then the repeats, then none until it moves.
    fn next_report(&self, cancelled: &AtomicBool) -> Reply {
        let mut state = self.shared.state();
        loop {
            if state.closed {
                return Reply::failed(wire::ESHUTDOWN);
            }
            if cancelled.load(Ordering::SeqCst) {
                return Reply::failed(wire::ECONNRESET);
            }
            let fresh = state.due == REPEATS;
            if fresh {
                state.due -= 1;
                return Reply::read(Self::report(state.axes));
            }
            let repeating = state.due > 0;
            let wait = if repeating { REPEAT_AFTER } else { SLICE };
            let (next, waited) = self
                .shared
                .changed
                .wait_timeout(state, wait)
                .unwrap_or_else(PoisonError::into_inner);
            state = next;
            if repeating && waited.timed_out() && state.due > 0 && state.due < REPEATS {
                state.due -= 1;
                return Reply::read(Self::report(state.axes));
            }
        }
    }

    fn control(&self, setup: [u8; 8], length: usize) -> Reply {
        let value = u16::from_le_bytes([setup[2], setup[3]]);
        let asked = usize::from(u16::from_le_bytes([setup[6], setup[7]])).min(length);
        let read = |mut data: Vec<u8>| {
            data.truncate(asked);
            Reply::read(data)
        };
        match (setup[0], setup[1]) {
            // GET_DESCRIPTOR, of the device and of its interface
            (0x80 | 0x81, 6) => match (value >> 8, value & 0xff) {
                (1, _) => read(DEVICE_DESCRIPTOR.to_vec()),
                (2, 0) => read(configuration_descriptor()),
                (3, 0) => read(vec![4, 3, 0x09, 0x04]),
                (3, 1) => read(string_descriptor(MANUFACTURER)),
                (3, 2) => read(string_descriptor(PRODUCT_NAME)),
                (0x21, _) => read(HID_DESCRIPTOR.to_vec()),
                (0x22, _) => read(REPORT_DESCRIPTOR.to_vec()),
                _ => Reply::failed(wire::EPIPE),
            },
            (0x80, 8) => read(vec![self.shared.state().configuration]),
            (0x80..=0x82, 0) => read(vec![0, 0]),
            (0x81, 10) => read(vec![0]),
            (0x00, 9) if value <= 1 => {
                self.shared.state().configuration = value as u8;
                Reply::sent(0)
            }
            // CLEAR_FEATURE, SET_INTERFACE 0; HID's SET_IDLE and SET_PROTOCOL
            (0x00..=0x02, 1) | (0x01, 11) if value == 0 => Reply::sent(0),
            (0x21, 10 | 11) => Reply::sent(0),
            // HID's GET_REPORT (input), GET_IDLE and GET_PROTOCOL
            (0xa1, 1) if value >> 8 == 1 => read(Self::report(self.shared.state().axes)),
            (0xa1, 2 | 3) => read(vec![0]),
            _ => Reply::failed(wire::EPIPE),
        }
    }
}

impl BlockingDevice for Wheel {
    fn describe(&self) -> wire::Device {
        wire::Device {
            path: format!("/nightsky/{BUSID}"),
            busid: BUSID.to_owned(),
            busnum: 99,
            devnum: 1,
            speed: 2,
            vendor: VENDOR,
            product: PRODUCT,
            bcd_device: 0x0100,
            configuration: self.shared.state().configuration,
            configurations: 1,
            interfaces: 1,
            ..Default::default()
        }
    }

    fn class(&self) -> u8 {
        3
    }

    fn transfer(&self, transfer: &Transfer, cancelled: &AtomicBool) -> Reply {
        if transfer.is_control() {
            return self.control(transfer.setup, transfer.length as usize);
        }
        if transfer.endpoint != ENDPOINT
            || transfer.direction != Direction::In
            || (transfer.length as usize) < REPORT_BYTES
        {
            return Reply::failed(wire::EPIPE);
        }
        self.next_report(cancelled)
    }

    fn close(&self) {
        self.shared.state().closed = true;
        self.shared.changed.notify_all();
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn control(setup: [u8; 8]) -> Reply {
        let length = u32::from(u16::from_le_bytes([setup[6], setup[7]]));
        let transfer = Transfer {
            seqnum: 1,
            endpoint: 0,
            direction: Direction::In,
            flags: 0,
            length,
            setup,
            data: Vec::new(),
            interval: 0,
            start_frame: 0,
            iso: Vec::new(),
        };
        Wheel::new().transfer(&transfer, &AtomicBool::new(false))
    }

    fn interrupt() -> Transfer {
        Transfer {
            seqnum: 2,
            endpoint: ENDPOINT,
            direction: Direction::In,
            flags: 0,
            length: 8,
            setup: [0; 8],
            data: Vec::new(),
            interval: 4,
            start_frame: 0,
            iso: Vec::new(),
        }
    }

    #[test]
    fn it_describes_one_hid_joystick() {
        let device = control([0x80, 6, 0, 1, 0, 0, 18, 0]).data;
        assert_eq!(device, DEVICE_DESCRIPTOR);
        // As a driver asks: the first nine bytes say how long the whole is.
        let head = control([0x80, 6, 0, 2, 0, 0, 9, 0]).data;
        assert_eq!(head.len(), 9);
        let whole = control([0x80, 6, 0, 2, 0, 0, 255, 0]).data;
        assert_eq!(
            whole.len(),
            usize::from(u16::from_le_bytes([head[2], head[3]]))
        );
        let mut at = 0;
        while at < whole.len() {
            at += usize::from(whole[at]);
        }
        assert_eq!(
            at,
            whole.len(),
            "every descriptor ends where the next starts"
        );
        let report = control([0x81, 6, 0, 0x22, 0, 0, 255, 0]).data;
        assert_eq!(report, REPORT_DESCRIPTOR);
        let name = control([0x80, 6, 2, 3, 9, 4, 255, 0]).data;
        assert_eq!(usize::from(name[0]), name.len());
        assert_eq!(control([0x80, 6, 0, 6, 0, 0, 10, 0]).status, wire::EPIPE);
        assert_eq!(control([0x21, 10, 0, 0, 0, 0, 0, 0]).status, 0);
    }

    #[test]
    fn the_report_descriptor_adds_up_to_the_report() {
        let (mut at, mut size, mut count, mut bits, mut open) = (0, 0, 0, 0, 0);
        while at < REPORT_DESCRIPTOR.len() {
            let head = REPORT_DESCRIPTOR[at];
            let bytes = [0, 1, 2, 4][usize::from(head & 3)];
            let value = usize::from(*REPORT_DESCRIPTOR.get(at + 1).unwrap_or(&0));
            match head & 0xfc {
                0x74 => size = value,
                0x94 => count = value,
                0x80 => bits += size * count,
                0xa0 => open += 1,
                0xc0 => open -= 1,
                _ => {}
            }
            at += 1 + bytes;
        }
        assert_eq!((at, open), (REPORT_DESCRIPTOR.len(), 0));
        assert_eq!(bits, 8 * REPORT_BYTES);
    }

    #[test]
    fn the_newest_position_goes_out_then_it_goes_quiet() {
        let wheel = Wheel::new();
        let go = AtomicBool::new(false);
        let next = |cancelled: &AtomicBool| wheel.transfer(&interrupt(), cancelled);
        assert_eq!(
            next(&go).data,
            [0x00, 0x80, 0, 0, 0, 0, 0, 0],
            "it starts in the middle"
        );
        wheel.turn(0x1234, 10, 20);
        wheel.turn(0xffff, 0xffff, 0);
        for _ in 0..REPEATS {
            assert_eq!(next(&go).data, [0xff, 0xff, 0xff, 0xff, 0, 0, 0, 0]);
        }
        let quiet = wheel.clone();
        let stop = Arc::new(AtomicBool::new(false));
        let seen = stop.clone();
        let waiting = std::thread::spawn(move || quiet.transfer(&interrupt(), &seen));
        std::thread::sleep(Duration::from_millis(60));
        assert!(!waiting.is_finished(), "nothing moved, nothing is sent");
        stop.store(true, Ordering::SeqCst);
        assert_eq!(waiting.join().unwrap().status, wire::ECONNRESET);
        wheel.close();
        assert_eq!(next(&go).status, wire::ESHUTDOWN);
    }
}
