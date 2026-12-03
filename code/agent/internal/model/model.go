package model

import "encoding/json"

// Point mirrors com.gien.monitor.common.metric.MetricPoint on the server side.
type Point struct {
	ObjectType string            `json:"objectType"`
	ObjectID   string            `json:"objectId"`
	MetricKey  string            `json:"metricKey"`
	Timestamp  int64             `json:"timestamp"`
	Value      float64           `json:"value"`
	Labels     map[string]string `json:"labels,omitempty"`
}

// Host describes the machine the agent runs on (sent on register).
type Host struct {
	Hostname string `json:"hostname"`
	IP       string `json:"ip"`
	OSType   string `json:"osType"`
}

// Envelope is the platform response wrapper: {code,message,data,...}.
type Envelope struct {
	Code    string          `json:"code"`
	Message string          `json:"message"`
	Data    json.RawMessage `json:"data"`
}