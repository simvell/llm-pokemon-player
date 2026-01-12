import torch
import torchvision.models as models
import torchvision.transforms as transforms
from PIL import Image

# Load a lightweight model
model = models.resnet18(pretrained=True)
model.eval()  # Set to evaluation mode

# Remove the classification head to get features
feature_extractor = torch.nn.Sequential(*list(model.children())[:-1])

# Prepare an image
transform = transforms.Compose([
    transforms.Resize(256),
    transforms.CenterCrop(224),
    transforms.ToTensor(),
    transforms.Normalize(mean=[0.485, 0.456, 0.406],
                         std=[0.229, 0.224, 0.225])
])
image = Image.open("pic255_705.png").convert("RGB")
input_tensor = transform(image).unsqueeze(0)
features = feature_extractor(input_tensor)
print("Extracted features shape:", features.shape)
