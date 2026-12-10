#include <OneWire.h>
#include <DallasTemperature.h>
#include <SoftwareSerial.h>

// Pin assignments (match the circuit diagram)
#define ONE_WIRE_BUS 9    // DS18B20 data pin
#define BUZZER_PIN   13   // Buzzer positive lead
#define BT_RX_PIN    11   // Arduino receives here <- HC-05 TXD
#define BT_TX_PIN    10   // Arduino sends here    -> HC-05 RXD

OneWire oneWire(ONE_WIRE_BUS);
DallasTemperature sensors(&oneWire);
SoftwareSerial BTSerial(BT_RX_PIN, BT_TX_PIN);  // (RX, TX)

float setTemp = 0;          // Target temperature sent by the app
bool  setTempReady = false; // No alarm until the app sends a value

String input = "";
unsigned long lastCharTime = 0;
unsigned long lastReadTime = 0;

void setup(void) {
  pinMode(BUZZER_PIN, OUTPUT);

  Serial.begin(9600);
  BTSerial.begin(9600);

  sensors.begin();
  sensors.setWaitForConversion(false);  // don't pause while the sensor measures
  sensors.requestTemperatures();

  Serial.println("System Ready. Send the set temperature from the app.");
}

// Apply the number received from the app
void applySetTemp() {
  if (input.length() > 0) {
    float value = input.toFloat();
    if (value >= -55 && value <= 125) {  // DS18B20 range
      setTemp = value;
      setTempReady = true;
      noTone(BUZZER_PIN);
      Serial.print("Set temperature: ");
      Serial.println(setTemp);
    }
    input = "";
  }
}

// Collect digits sent by the app, with or without a newline at the end
void readBluetooth() {
  while (BTSerial.available()) {
    char c = BTSerial.read();
    if (isDigit(c) || c == '.' || c == '-') {
      if (input.length() < 8) input += c;
      lastCharTime = millis();
    } else {
      applySetTemp();  // newline or any other character ends the number
    }
  }

  if (input.length() > 0 && millis() - lastCharTime > 200) {
    applySetTemp();
  }
}

void loop(void) {
  readBluetooth();

  // Read the temperature every 2 seconds
  if (millis() - lastReadTime >= 2000) {
    lastReadTime = millis();

    float tempC = sensors.getTempCByIndex(0);

    if (tempC != DEVICE_DISCONNECTED_C) {
      Serial.print("Temperature: ");
      Serial.print(tempC);
      Serial.println(" °C");
      BTSerial.println(tempC);

      if (setTempReady && tempC >= setTemp) {
        tone(BUZZER_PIN, 2000, 1000);  // beep 1 s on, 1 s off
      } else {
        noTone(BUZZER_PIN);
      }
    } else {
      Serial.println("Error: Could not read temperature data");
      BTSerial.println("Sensor Error");
      noTone(BUZZER_PIN);
    }

    sensors.requestTemperatures();  // start the next measurement
  }
}
