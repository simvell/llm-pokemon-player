import lpips
import torch
from PIL import Image
import torchvision.transforms as transforms

# Set up device: use MPS if available on Mac Silicon
device = torch.device("mps" if torch.backends.mps.is_available() else "cpu")

# Initialize LPIPS with the 'alex' network and move to device
loss_fn = lpips.LPIPS(net='alex').to(device)
loss_fn.eval()  # Ensure the model is in evaluation mode

# Define a transformation for the images
transform = transforms.Compose([
    transforms.Resize((64, 64)),  # Adjust the size as needed
    transforms.ToTensor(),
])

# Load and preprocess images; move tensors to the device
img1 = Image.open("pic255_705.png").convert("RGB")
img2 = Image.open("pic340_450.png").convert("RGB")
tensor1 = transform(img1).unsqueeze(0).to(device)
tensor2 = transform(img2).unsqueeze(0).to(device)

# Normalize tensors to [-1, 1] as expected by LPIPS
tensor1 = 2 * tensor1 - 1
tensor2 = 2 * tensor2 - 1

# Optionally, use half precision if supported:
loss_fn.half()
tensor1 = tensor1.half()
tensor2 = tensor2.half()

# Compute LPIPS distance without gradient tracking
with torch.no_grad():
    distance = loss_fn(tensor1, tensor2)

print("LPIPS distance:", distance.item())
