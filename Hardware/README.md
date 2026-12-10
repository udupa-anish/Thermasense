# Bluetooth Temperature Monitor with Alarm

An Arduino Nano reads a DS18B20 temperature sensor, sends the reading to a phone through an HC-05 Bluetooth module, and beeps when the temperature set in the mobile app is reached.

## Components

- Arduino Nano
- DS18B20 temperature sensor
- HC-05 Bluetooth module
- Passive piezo buzzer
- 4.7 kΩ resistor (DS18B20 pull-up)
- 1 kΩ and 2 kΩ resistors (voltage divider for HC-05 RXD)
- Jumper wires and USB cable
- Phone with a Bluetooth serial app. The HC-05 uses Bluetooth Classic, so it generally does not work with iPhones.

## Wiring

| Component pin | Connects to |
|---|---|
| DS18B20 VDD | 5V |
| DS18B20 GND | GND |
| DS18B20 DQ (data) | D9 |
| 4.7 kΩ resistor | Between DQ and 5V |
| HC-05 VCC | 5V |
| HC-05 GND | GND |
| HC-05 TXD | D11 |
| HC-05 RXD | D10, through the voltage divider |
| Buzzer (+) | D13 |
| Buzzer (-) | GND |

**Voltage divider:** D10 → 1 kΩ → HC-05 RXD, and 2 kΩ from HC-05 RXD to GND. The divider and the 4.7 kΩ value are recommended changes to the original circuit diagram.

## Software setup

1. Install the Arduino IDE.
2. In the Library Manager, install **OneWire** and **DallasTemperature**. SoftwareSerial is already included.
3. Put `temperature_monitor.ino` in a folder named `temperature_monitor` and open it.
4. Select **Arduino Nano** and the correct port. If uploading fails on a clone board, try **Processor: ATmega328P (Old Bootloader)**.
5. Upload the sketch.

## How to use

1. Power the circuit.
2. Pair the phone with the HC-05 (the PIN is usually `1234` or `0000`).
3. Open the app and connect to the HC-05.
4. The temperature in °C arrives about every 2 seconds.
5. Send the set temperature as plain text, for example `40` or `37.5`.
6. The buzzer beeps while the temperature is at or above the set value.

The set temperature is not saved. Send it again after a reset or power loss.

## Troubleshooting

| Problem | What to check |
|---|---|
| `Sensor Error` | DS18B20 wiring and the pull-up resistor |
| No data on the phone | App is connected, TXD → D11, baud rate 9600 |
| Set temperature ignored | RXD → D10 and the divider. The app must send text |
| No beep | Buzzer on D13 and GND, set value sent and reached |

To debug, open the Serial Monitor at **9600 baud**. A received value appears as `Set temperature: ...`.
