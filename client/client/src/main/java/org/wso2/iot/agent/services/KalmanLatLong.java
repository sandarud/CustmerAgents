/*
 * Copyright (C) 2020. Entgra (Pvt) Ltd, https://entgra.io
 * All Rights Reserved.
 *
 * Unauthorized copying/redistribution of this file, via any medium
 * is strictly prohibited.
 * Proprietary and confidential.
 *
 * Licensed under the Entgra Commercial License,
 * Version 1.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 *
 * You may obtain a copy of the License at
 * https://entgra.io/licenses/entgra-commercial/1.0
 */
package org.wso2.iot.agent.services;

public class KalmanLatLong {

	private final float MinAccuracy = 1;
	private float Q_metres_per_second;
	private long TimeStamp_milliseconds;
	private double lat;
	private double lng;
	private float variance;
	public int consecutiveRejectCount;

	public KalmanLatLong(float Q_metres_per_second) {
		this.Q_metres_per_second = Q_metres_per_second;
		variance = -1;
		consecutiveRejectCount = 0;
	}

	public double get_lat() {
		return lat;
	}

	public double get_lng() {
		return lng;
	}

	public void Process(double lat_measurement, double lng_measurement, float accuracy, long TimeStamp_milliseconds,
			float Q_metres_per_second) {

		this.Q_metres_per_second = Q_metres_per_second;
		
		if (accuracy < MinAccuracy)
			accuracy = MinAccuracy;
		if (variance < 0) {
			// if variance < 0, object is unitialised, so initialise with current values
			this.TimeStamp_milliseconds = TimeStamp_milliseconds;
			lat = lat_measurement;
			lng = lng_measurement;
			variance = accuracy * accuracy;
		} else {
			long TimeInc_milliseconds = TimeStamp_milliseconds
					- this.TimeStamp_milliseconds;
			if (TimeInc_milliseconds > 0) {
				// time has moved on, so the uncertainty in the current position increases
				variance += TimeInc_milliseconds * Q_metres_per_second
						* Q_metres_per_second / 1000;
				this.TimeStamp_milliseconds = TimeStamp_milliseconds;
			}

			// Kalman gain matrix K = Covarariance * Inverse(Covariance + MeasurementVariance)
			// NB: because K is dimensionless, it doesn't matter that variance has different units to lat and lng
			float K = variance / (variance + accuracy * accuracy);
			// apply K
			lat += K * (lat_measurement - lat);
			lng += K * (lng_measurement - lng);
			// new Covarariance matrix is (IdentityMatrix - K) * Covarariance
			variance = (1 - K) * variance;
		}
	}

	public void setConsecutiveRejectCount(int consecutiveRejectCount) {
		this.consecutiveRejectCount = consecutiveRejectCount;
	}
}