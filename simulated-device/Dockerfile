FROM python:3.13-alpine

WORKDIR /app
COPY modbus_server.py /app/modbus_server.py

EXPOSE 1502
CMD ["python", "-u", "/app/modbus_server.py"]

