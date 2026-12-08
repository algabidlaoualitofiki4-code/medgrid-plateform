package com.medgrid.simulator.service;

import com.medgrid.simulator.model.IngestResult;
import com.medgrid.simulator.model.VitalSample;
import java.util.List;

public interface VitalStreamer {
  IngestResult send(List<VitalSample> samples);
}
