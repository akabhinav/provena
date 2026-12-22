variable "region" {
  description = "Where the data of the customers of this cell lives"
  type        = string
  default     = "ap-south-1"
}

variable "cell" {
  description = "A short name for this cell, such as in-1"
  type        = string
  validation {
    condition     = can(regex("^[a-z][a-z0-9-]{1,14}$", var.cell))
    error_message = "Use small letters, digits and dashes, 15 characters at most."
  }
}

variable "is_production" {
  description = "Production keeps a second database ready, one exit for each zone, and refuses to be deleted by mistake"
  type        = bool
  default     = true
}

variable "admin_networks" {
  description = "Networks that may reach the Kubernetes API, such as your VPN"
  type        = list(string)
}

variable "database_size" {
  type    = string
  default = "db.r8g.large"
}

variable "cache_size" {
  type    = string
  default = "cache.t4g.small"
}
