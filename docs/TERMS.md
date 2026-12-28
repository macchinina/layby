# Layby terms of use

Layby is free, open-source software under the [MIT licence](../LICENSE), provided **as is**, without warranty of any
kind. You use it at your own risk and stay responsible for driving safely and following the law where you drive.
Video, games and web pages only work while the car is parked. What Layby collects is described in the
[privacy details](PRIVACY.md).

## OBD-II adapters (from 6.0.0-beta1, experimental)

Layby can show your engine's own readings (revs, coolant temperature, throttle, engine load, fuel level, outside air,
battery voltage) through a small OBD-II adapter that you plug into the car's diagnostic socket.

**What works.** Bluetooth LE adapters with a genuine **ELM327** chip (version 1.5 or later). Classic-Bluetooth-only,
Wi-Fi and USB adapters are not supported. Layby asks only the standard OBD-II readings ("mode 01") that every petrol car
sold in the EU since 2001 (diesel since 2004) and in the US since 1996 has to give; which ones your car answers depends
on the car. Electric cars often give few or none.

**Recommended adapter.** **Vgate iCar Pro BLE 4.0** (about €25–35): Bluetooth LE, a genuine ELM327 v2.x chip, and it
goes to sleep by itself when the car is off, so it can stay plugged in. **Veepeak OBDCheck BLE / BLE+** also has a
genuine chip, but doesn't sleep by itself: unplug it when you leave the car. Avoid unbranded "ELM327 v2.1" clones:
many drop the connection or give wrong answers.

**Conditions.**
- Layby only **reads**. It never sends a command that writes, codes, resets or clears anything in the car, fault codes
  included. It is not a diagnostic or repair tool, and its readings are for interest only: always rely on the car's own
  instruments and warning lights.
- You plug the adapter in and take it out yourself. Check that it doesn't get in the way of your feet or the pedals,
  and leave it in only if it sleeps by itself when the car is off: a device that stays awake can drain the car's
  battery.
- Some car makers say that devices in the diagnostic socket may affect the warranty if they cause a fault. Check your
  car's warranty terms if in doubt.
- This feature is experimental and may not work with every car or adapter. Layby isn't made by, linked to or endorsed
  by any car or adapter maker; the adapters above are a recommendation from their published specifications, not a guarantee.
