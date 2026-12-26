# The wheel page as a USB steering wheel

The bottom screen's wheel page can be a real steering wheel to the PC instead of a gamepad: steering, gas and brake on axes of their own, 16 bits each. Choose it in the wheel page's settings under **On the PC this is a**. The other buttons and the right stick stay a gamepad's. The wheel has no force feedback.

It goes through Rubylight's USB forwarding as a virtual USB device (`protocol/client/src/usb/wheel.rs`), so the PC needs Rubylight. While the PC takes no wheel, the page works as a gamepad.

## Rubylight on Linux

Rubylight attaches USB devices through the kernel's `vhci_hcd` module and needs write access to it. In a terminal on the PC, as your own user:

```sh
echo vhci-hcd | sudo tee /etc/modules-load.d/vhci-hcd.conf
echo "ACTION!=\"remove\", SUBSYSTEM==\"platform\", KERNEL==\"vhci_hcd.0\", RUN+=\"/usr/bin/chown $USER /sys/devices/platform/vhci_hcd.0/attach\"" | sudo tee /etc/udev/rules.d/60-vhci-wheel.rules
sudo udevadm control --reload
sudo modprobe vhci-hcd
sudo udevadm trigger /sys/devices/platform/vhci_hcd.0
```

Programs of your user can then add virtual USB devices to the PC. Deleting the two files and restarting undoes it.

In Rubylight's console turn on **Settings > Sound & controls > USB devices > USB forwarding**, then open this device's **Settings** on the **Devices** page and tick **USB devices** under **Custom permissions**. Connect again.

## Rubylight on Windows

Install usbip-win2 (Rubylight's installer offers it as **USB audio and haptics support**), then set the same two switches in the console.

## GTA VI

The game itself takes no steering wheel. On PengVIn the [Wheel Bridge](https://github.com/trevorkinzer/wheel-bridge) mod adds it. It recognizes a wheel by its USB vendor, so this one carries MOZA's vendor id (346E) with a product id of its own (4E53), and has its axes where that mod expects them: steering X, gas Z, brake RZ.
